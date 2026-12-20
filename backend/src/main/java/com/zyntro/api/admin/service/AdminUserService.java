package com.zyntro.api.admin.service;

import com.zyntro.api.admin.dto.AdminDtos.AdminUpdateUserRoleRequest;
import com.zyntro.api.admin.dto.AdminDtos.AdminUserDto;
import com.zyntro.api.auth.config.JwtProperties;
import com.zyntro.api.auth.domain.Role;
import com.zyntro.api.auth.repository.RefreshTokenRepository;
import com.zyntro.api.auth.security.TokenBlacklistService;
import com.zyntro.api.auth.security.ZyntroPrincipal;
import com.zyntro.api.common.api.PagedResponse;
import com.zyntro.api.common.exception.AppException;
import com.zyntro.api.user.domain.User;
import com.zyntro.api.user.repository.UserRepository;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AdminUserService {

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final TokenBlacklistService tokenBlacklistService;
    private final JwtProperties jwtProperties;
    private final AdminAuditService adminAuditService;

    @Transactional(readOnly = true)
    public PagedResponse<AdminUserDto> listUsers(Role role, String rawQuery, int rawPage, int rawSize) {
        int page = AdminAuditService.clampPage(rawPage);
        int size = AdminAuditService.clampSize(rawSize);
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        String query = normalizeQuery(rawQuery);
        Specification<User> spec = (root, cq, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.isFalse(root.get("deleted")));
            if (role != null) {
                predicates.add(cb.equal(root.get("role"), role));
            }
            if (query != null) {
                String pattern = "%" + query.toLowerCase(Locale.ROOT)
                        .replace("\\", "\\\\")
                        .replace("%", "\\%")
                        .replace("_", "\\_") + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(cb.coalesce(root.get("email"), "")), pattern, '\\'),
                        cb.like(cb.lower(cb.coalesce(root.get("fullName"), "")), pattern, '\\'),
                        cb.like(cb.lower(cb.coalesce(root.get("phone"), "")), pattern, '\\')
                ));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
        Page<User> result = userRepository.findAll(spec, pageable);
        return PagedResponse.from(result, AdminUserDto::from);
    }

    @Transactional
    public AdminUserDto updateUserRole(
            UUID targetUserId,
            AdminUpdateUserRoleRequest request,
            ZyntroPrincipal principal
    ) {
        User target = userRepository.findByIdAndDeletedFalse(targetUserId)
                .orElseThrow(() -> new AppException("USER_NOT_FOUND", "User not found.", HttpStatus.NOT_FOUND));

        Role nextRole = request.role();
        Role previousRole = target.getRole();

        if (principal != null && targetUserId.equals(principal.userId()) && nextRole != previousRole) {
            throw new AppException(
                    "SELF_ROLE_CHANGE_FORBIDDEN",
                    "You cannot change your own role.",
                    HttpStatus.CONFLICT
            );
        }

        if (previousRole == Role.SUPER_ADMIN && nextRole != Role.SUPER_ADMIN) {
            List<User> superAdmins = userRepository.findActiveByRoleForUpdate(Role.SUPER_ADMIN);
            if (superAdmins.size() <= 1) {
                throw new AppException(
                        "LAST_SUPER_ADMIN",
                        "Cannot demote the last active SUPER_ADMIN account.",
                        HttpStatus.CONFLICT
                );
            }
        }

        if (previousRole == nextRole) {
            return AdminUserDto.from(target);
        }

        Map<String, Object> before = snapshotOf(target, null);
        target.setRole(nextRole);
        User saved = userRepository.save(target);

        Duration accessTtl = Duration.ofMillis(Math.max(60_000L, jwtProperties.accessTokenExpirationMs()));
        tokenBlacklistService.revokeAllForUser(saved.getId(), accessTtl);
        refreshTokenRepository.revokeAllByUserId(saved.getId(), Instant.now());

        Map<String, Object> after = snapshotOf(saved, request.reason().trim());
        adminAuditService.record(principal, "USER_ROLE_CHANGE", "USER", saved.getId().toString(), before, after);

        return AdminUserDto.from(saved);
    }

    private static String normalizeQuery(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        return trimmed.length() > 160 ? trimmed.substring(0, 160) : trimmed;
    }

    private static Map<String, Object> snapshotOf(User u, String reason) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", u.getId() != null ? u.getId().toString() : null);
        map.put("email", u.getEmail());
        map.put("role", u.getRole() != null ? u.getRole().name() : null);
        map.put("active", !u.isDeleted());
        if (reason != null) {
            map.put("reason", reason);
        }
        return map;
    }
}
