package com.zyntro.api.search.controller;

import com.zyntro.api.admin.service.AdminAuditService;
import com.zyntro.api.auth.config.CorsProperties;
import com.zyntro.api.auth.config.JwtProperties;
import com.zyntro.api.auth.config.SecurityConfig;
import com.zyntro.api.auth.domain.Role;
import com.zyntro.api.auth.security.JwtAuthenticationFilter;
import com.zyntro.api.auth.security.JwtService;
import com.zyntro.api.auth.security.TokenBlacklistService;
import com.zyntro.api.auth.security.ZyntroPrincipal;
import com.zyntro.api.common.exception.AppException;
import com.zyntro.api.common.exception.GlobalExceptionHandler;
import com.zyntro.api.search.dto.AdminReindexResultDto;
import com.zyntro.api.search.dto.AdminSearchStatusDto;
import com.zyntro.api.search.service.SearchSyncService;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.UUID;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = AdminSearchController.class)
@Import({SecurityConfig.class, GlobalExceptionHandler.class, JwtAuthenticationFilter.class})
@EnableConfigurationProperties({CorsProperties.class, JwtProperties.class})
@TestPropertySource(properties = {
        "JWT_SECRET=zyntro-unit-test-secret-key-must-be-at-least-256-bits-long-12345",
        "POSTGRES_PASSWORD=test",
        "MONGO_PASSWORD=test",
        "REDIS_PASSWORD=test",
        "ZYNTRO_SMS_PROVIDER=mock"
})
class AdminSearchControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private SearchSyncService searchSyncService;
    @MockitoBean
    private AdminAuditService adminAuditService;
    @MockitoBean
    private JwtService jwtService;
    @MockitoBean
    private TokenBlacklistService tokenBlacklistService;

    @Test
    void enforcesCatalogManagerOrSuperAdminRbacAndReturnsStatusAndReindexResult() throws Exception {
        mockMvc.perform(get("/api/v1/admin/search/status"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("UNAUTHORIZED"));

        ZyntroPrincipal customer = new ZyntroPrincipal(
                UUID.randomUUID(), Role.CUSTOMER, "jti-c", Instant.now().plusSeconds(600), Instant.now()
        );
        when(jwtService.parseAccessToken("cust-jwt")).thenReturn(customer);
        when(tokenBlacklistService.isBlacklisted("jti-c")).thenReturn(false);
        when(tokenBlacklistService.isRevokedForUser(customer.userId(), customer.issuedAt())).thenReturn(false);

        mockMvc.perform(post("/api/v1/admin/search/reindex")
                        .header("Authorization", "Bearer cust-jwt"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("FORBIDDEN"));

        mockMvc.perform(post("/api/v1/admin/search/reindex")
                        .cookie(new Cookie(JwtAuthenticationFilter.ACCESS_COOKIE_NAME, "adm-jwt")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("CSRF_REQUIRED"));

        ZyntroPrincipal manager = new ZyntroPrincipal(
                UUID.randomUUID(), Role.CATALOG_MANAGER, "jti-m", Instant.now().plusSeconds(600), Instant.now()
        );
        when(jwtService.parseAccessToken("mgr-jwt")).thenReturn(manager);
        when(tokenBlacklistService.isBlacklisted("jti-m")).thenReturn(false);
        when(tokenBlacklistService.isRevokedForUser(manager.userId(), manager.issuedAt())).thenReturn(false);

        Instant now = Instant.now();
        when(searchSyncService.getStatus()).thenReturn(new AdminSearchStatusDto(
                true, true, "zyntro_products", "zyntro_products_v1000", 160L, 160L,
                true, false, now, 340L, 28L
        ));

        mockMvc.perform(get("/api/v1/admin/search/status")
                        .header("Authorization", "Bearer mgr-jwt"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.healthy").value(true))
                .andExpect(jsonPath("$.data.indexedDocuments").value(160))
                .andExpect(jsonPath("$.data.inSync").value(true));

        when(searchSyncService.fullReindex()).thenReturn(new AdminReindexResultDto(
                "zyntro_products_v2000", 160L, 0L, 28, 320L, now
        ));

        mockMvc.perform(post("/api/v1/admin/search/reindex")
                        .header("Authorization", "Bearer mgr-jwt"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.collectionName").value("zyntro_products_v2000"))
                .andExpect(jsonPath("$.data.indexedDocuments").value(160));

        when(searchSyncService.fullReindex()).thenThrow(new AppException(
                "REINDEX_IN_PROGRESS", "Reindex already running.", HttpStatus.CONFLICT
        ));
        mockMvc.perform(post("/api/v1/admin/search/reindex")
                        .header("Authorization", "Bearer mgr-jwt"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("REINDEX_IN_PROGRESS"));
    }
}
