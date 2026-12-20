package com.zyntro.api.admin.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.zyntro.api.admin.domain.AdminAuditLog;
import com.zyntro.api.admin.repository.AdminAuditLogRepository;
import com.zyntro.api.auth.domain.Role;
import com.zyntro.api.auth.security.ZyntroPrincipal;
import com.zyntro.api.user.domain.User;
import com.zyntro.api.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminAuditServiceTest {

    @Mock
    private AdminAuditLogRepository auditLogRepository;
    @Mock
    private UserRepository userRepository;
    @Spy
    private ObjectMapper objectMapper = new ObjectMapper();

    @InjectMocks
    private AdminAuditService auditService;

    @Test
    void redactSnapshotStripsAllSensitiveFieldsRecursively() {
        Map<String, Object> raw = new LinkedHashMap<>();
        raw.put("email", "admin@zyntro.local");
        raw.put("role", "SUPER_ADMIN");
        raw.put("password", "PlainSecret1!");
        raw.put("passwordHash", "$2a$10$hash");
        raw.put("password_hash", "$2a$10$hash2");
        raw.put("token", "jwt-token");
        raw.put("accessToken", "access-xyz");
        raw.put("secret", "top-secret");
        raw.put("authorization", "Bearer abc");
        raw.put("otp", "123456");
        raw.put("rawPayload", "{\"card\":\"4111\"}");
        raw.put("paymentPayload", "{\"pan\":\"4111\"}");
        raw.put("nested", Map.of(
                "safeField", "keep-me",
                "webhookSecret", "whsec_123",
                "otpCode", "654321",
                "hmac", "deadbeef"
        ));
        raw.put("items", List.of(
                Map.of("sku", "SKU-1", "apiKey", "key-secret")
        ));

        Map<String, Object> clean = auditService.redactSnapshot(raw);

        assertThat(clean)
                .containsEntry("email", "admin@zyntro.local")
                .containsEntry("role", "SUPER_ADMIN")
                .doesNotContainKeys(
                        "password", "passwordHash", "password_hash", "token",
                        "accessToken", "secret", "authorization", "otp",
                        "rawPayload", "paymentPayload"
                );

        @SuppressWarnings("unchecked")
        Map<String, Object> nested = (Map<String, Object>) clean.get("nested");
        assertThat(nested)
                .containsEntry("safeField", "keep-me")
                .doesNotContainKeys("webhookSecret", "otpCode", "hmac");

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> items = (List<Map<String, Object>>) clean.get("items");
        assertThat(items).hasSize(1);
        assertThat(items.get(0))
                .containsEntry("sku", "SKU-1")
                .doesNotContainKey("apiKey");
    }

    @Test
    void recordResolvesActorEmailNormalizesActionAndClampsPagination() {
        UUID actorId = UUID.randomUUID();
        User actor = new User();
        actor.setId(actorId);
        actor.setEmail("boss@zyntro.local");
        when(userRepository.findById(actorId)).thenReturn(Optional.of(actor));

        ZyntroPrincipal principal = new ZyntroPrincipal(
                actorId, Role.SUPER_ADMIN, "jti-1", Instant.now().plusSeconds(600), Instant.now()
        );
        auditService.record(
                principal,
                "stock_adjust",
                "sku_inventory",
                "SKU-100",
                Map.of("availableQty", 2, "secret", "hide"),
                Map.of("availableQty", 10, "token", "hide")
        );

        ArgumentCaptor<AdminAuditLog> captor = ArgumentCaptor.forClass(AdminAuditLog.class);
        verify(auditLogRepository).save(captor.capture());

        AdminAuditLog saved = captor.getValue();
        assertThat(saved.getActorUserId()).isEqualTo(actorId);
        assertThat(saved.getActorEmail()).isEqualTo("boss@zyntro.local");
        assertThat(saved.getActorRole()).isEqualTo("SUPER_ADMIN");
        assertThat(saved.getAction()).isEqualTo("STOCK_ADJUST");
        assertThat(saved.getEntityType()).isEqualTo("SKU_INVENTORY");
        assertThat(saved.getEntityId()).isEqualTo("SKU-100");
        assertThat(saved.getBeforeSnapshot()).containsEntry("availableQty", 2).doesNotContainKey("secret");
        assertThat(saved.getAfterSnapshot()).containsEntry("availableQty", 10).doesNotContainKey("token");

        assertThat(AdminAuditService.clampPage(-5)).isZero();
        assertThat(AdminAuditService.clampPage(99999)).isEqualTo(1000);
        assertThat(AdminAuditService.clampSize(0)).isEqualTo(1);
        assertThat(AdminAuditService.clampSize(200)).isEqualTo(48);
    }

    @Test
    void escapeLikePatternEscapesWildcardsAndBackslash() {
        assertThat(AdminAuditService.escapeLikePattern("a%b_c\\d")).isEqualTo("%a\\%b\\_c\\\\d%");
    }
}
