package com.zyntro.api.admin.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zyntro.api.admin.domain.AdminAuditLog;
import com.zyntro.api.admin.dto.AdminDtos.AdminAuditLogDto;
import com.zyntro.api.admin.repository.AdminAuditLogRepository;
import com.zyntro.api.auth.security.ZyntroPrincipal;
import com.zyntro.api.common.api.PagedResponse;
import com.zyntro.api.user.domain.User;
import com.zyntro.api.user.repository.UserRepository;
import jakarta.persistence.criteria.Predicate;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class AdminAuditService {

    public static final int MAX_PAGE = 1000;
    public static final int MAX_SIZE = 48;
    private static final int MAX_DEPTH = 6;
    private static final int MAX_STRING_LENGTH = 1000;

    private static final Set<String> SENSITIVE_EXACT_KEYS = Set.of(
            "password",
            "passwordhash",
            "password_hash",
            "currentpassword",
            "newpassword",
            "token",
            "accesstoken",
            "refreshtoken",
            "idtoken",
            "csrftoken",
            "secret",
            "clientsecret",
            "webhooksecret",
            "hmacsecret",
            "authorization",
            "cookie",
            "setcookie",
            "set-cookie",
            "otp",
            "otpcode",
            "cvv",
            "cvc",
            "pan",
            "cardnumber",
            "creditcard",
            "rawpayload",
            "paymentpayload",
            "webhookpayload",
            "apikey",
            "privatekey",
            "signature",
            "hmac"
    );

    private static final List<String> SENSITIVE_SUBSTRINGS = List.of(
            "password",
            "secret",
            "token",
            "authorization",
            "otp",
            "rawpayload",
            "paymentpayload",
            "webhookpayload",
            "cardnumber",
            "privatekey",
            "apikey"
    );

    private final AdminAuditLogRepository auditLogRepository;
    private final UserRepository userRepository;
    private final ObjectMapper objectMapper;

    @Transactional
    public void record(
            ZyntroPrincipal principal,
            String action,
            String entityType,
            String entityId,
            Object beforeSnapshot,
            Object afterSnapshot
    ) {
        UUID actorId = principal != null ? principal.userId() : null;
        String actorRole = principal != null && principal.role() != null ? principal.role().name() : "UNKNOWN";
        record(actorId, null, actorRole, action, entityType, entityId, beforeSnapshot, afterSnapshot, resolveRemoteAddr());
    }

    @Transactional
    public void record(
            UUID actorUserId,
            String actorEmail,
            String actorRole,
            String action,
            String entityType,
            String entityId,
            Object beforeSnapshot,
            Object afterSnapshot,
            String ipAddress
    ) {
        String resolvedEmail = actorEmail;
        if ((resolvedEmail == null || resolvedEmail.isBlank()) && actorUserId != null) {
            resolvedEmail = userRepository.findById(actorUserId)
                    .map(User::getEmail)
                    .orElse(null);
        }

        AdminAuditLog entry = new AdminAuditLog();
        entry.setActorUserId(actorUserId);
        entry.setActorEmail(truncate(resolvedEmail, 255));
        entry.setActorRole(truncate(actorRole != null && !actorRole.isBlank() ? actorRole : "UNKNOWN", 32));
        entry.setAction(truncate(action != null ? action.trim().toUpperCase(Locale.ROOT) : "UNKNOWN", 80));
        entry.setEntityType(truncate(entityType != null ? entityType.trim().toUpperCase(Locale.ROOT) : "UNKNOWN", 80));
        entry.setEntityId(truncate(entityId, 160));
        entry.setBeforeSnapshot(redactSnapshot(beforeSnapshot));
        entry.setAfterSnapshot(redactSnapshot(afterSnapshot));
        entry.setIpAddress(truncate(ipAddress, 64));
        auditLogRepository.save(entry);
    }

    @Transactional(readOnly = true)
    public PagedResponse<AdminAuditLogDto> listAuditLogs(
            String action,
            String entityType,
            String actorEmail,
            Instant from,
            Instant to,
            int rawPage,
            int rawSize
    ) {
        int page = clampPage(rawPage);
        int size = clampSize(rawSize);
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));

        String normalizedAction = normalizeUpperFilter(action);
        String normalizedEntity = normalizeUpperFilter(entityType);
        String normalizedEmail = normalizeLowerFilter(actorEmail);

        Specification<AdminAuditLog> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (normalizedAction != null) {
                predicates.add(cb.equal(cb.upper(root.get("action")), normalizedAction));
            }
            if (normalizedEntity != null) {
                predicates.add(cb.equal(cb.upper(root.get("entityType")), normalizedEntity));
            }
            if (normalizedEmail != null) {
                predicates.add(cb.like(cb.lower(cb.coalesce(root.get("actorEmail"), "")), escapeLikePattern(normalizedEmail), '\\'));
            }
            if (from != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"), from));
            }
            if (to != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("createdAt"), to));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };

        Page<AdminAuditLog> result = auditLogRepository.findAll(spec, pageable);
        return PagedResponse.from(result, AdminAuditLogDto::from);
    }

    public Map<String, Object> redactSnapshot(Object raw) {
        if (raw == null) {
            return null;
        }
        try {
            Map<String, Object> map;
            if (raw instanceof Map<?, ?> rawMap) {
                map = new LinkedHashMap<>();
                for (Map.Entry<?, ?> entry : rawMap.entrySet()) {
                    if (entry.getKey() != null) {
                        map.put(String.valueOf(entry.getKey()), entry.getValue());
                    }
                }
            } else {
                map = objectMapper.convertValue(raw, new TypeReference<LinkedHashMap<String, Object>>() {});
            }
            return sanitizeMap(map, 0);
        } catch (IllegalArgumentException ex) {
            log.debug("Failed to serialize audit snapshot ({}): {}", raw.getClass().getSimpleName(), ex.getMessage());
            Map<String, Object> fallback = new LinkedHashMap<>();
            fallback.put("type", raw.getClass().getSimpleName());
            fallback.put("redacted", true);
            return fallback;
        }
    }

    private Map<String, Object> sanitizeMap(Map<?, ?> source, int depth) {
        if (source == null || depth >= MAX_DEPTH) {
            return Map.of();
        }
        Map<String, Object> clean = new LinkedHashMap<>();
        for (Map.Entry<?, ?> entry : source.entrySet()) {
            if (entry.getKey() == null) {
                continue;
            }
            String key = String.valueOf(entry.getKey());
            if (isSensitiveKey(key)) {
                continue;
            }
            clean.put(key, sanitizeValue(entry.getValue(), depth + 1));
        }
        return clean;
    }

    private Object sanitizeValue(Object value, int depth) {
        if (value == null) {
            return null;
        }
        if (value instanceof Map<?, ?> nestedMap) {
            return sanitizeMap(nestedMap, depth);
        }
        if (value instanceof List<?> list) {
            if (depth >= MAX_DEPTH) {
                return List.of();
            }
            List<Object> cleanList = new ArrayList<>(Math.min(list.size(), 100));
            int limit = Math.min(list.size(), 100);
            for (int i = 0; i < limit; i++) {
                cleanList.add(sanitizeValue(list.get(i), depth + 1));
            }
            return cleanList;
        }
        if (value instanceof String str) {
            return str.length() > MAX_STRING_LENGTH ? str.substring(0, MAX_STRING_LENGTH) : str;
        }
        if (value instanceof Number || value instanceof Boolean) {
            return value;
        }
        return truncate(String.valueOf(value), MAX_STRING_LENGTH);
    }

    static boolean isSensitiveKey(String key) {
        if (key == null || key.isBlank()) {
            return false;
        }
        String lower = key.trim().toLowerCase(Locale.ROOT);
        if (SENSITIVE_EXACT_KEYS.contains(lower)) {
            return true;
        }
        String compact = lower.replace("_", "").replace("-", "");
        if (SENSITIVE_EXACT_KEYS.contains(compact)) {
            return true;
        }
        for (String sub : SENSITIVE_SUBSTRINGS) {
            if (compact.contains(sub)) {
                return true;
            }
        }
        return false;
    }

    public static String resolveRemoteAddr() {
        RequestAttributes attrs = RequestContextHolder.getRequestAttributes();
        if (attrs instanceof ServletRequestAttributes servletAttrs) {
            HttpServletRequest req = servletAttrs.getRequest();
            if (req != null) {
                return req.getRemoteAddr();
            }
        }
        return null;
    }

    public static int clampPage(int page) {
        return Math.max(0, Math.min(page, MAX_PAGE));
    }

    public static int clampSize(int size) {
        return Math.max(1, Math.min(size, MAX_SIZE));
    }

    public static String escapeLikePattern(String normalizedLower) {
        return "%" + normalizedLower
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_") + "%";
    }

    private static String normalizeUpperFilter(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String trimmed = value.trim().toUpperCase(Locale.ROOT);
        return trimmed.length() > 80 ? trimmed.substring(0, 80) : trimmed;
    }

    private static String normalizeLowerFilter(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String trimmed = value.trim().toLowerCase(Locale.ROOT);
        return trimmed.length() > 160 ? trimmed.substring(0, 160) : trimmed;
    }

    private static String truncate(String value, int maxLen) {
        if (value == null) {
            return null;
        }
        return value.length() > maxLen ? value.substring(0, maxLen) : value;
    }
}
