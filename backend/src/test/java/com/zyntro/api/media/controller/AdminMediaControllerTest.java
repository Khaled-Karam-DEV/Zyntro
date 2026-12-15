package com.zyntro.api.media.controller;

import com.zyntro.api.auth.config.CorsProperties;
import com.zyntro.api.auth.config.JwtProperties;
import com.zyntro.api.auth.config.SecurityConfig;
import com.zyntro.api.auth.domain.Role;
import com.zyntro.api.auth.security.JwtAuthenticationFilter;
import com.zyntro.api.auth.security.JwtService;
import com.zyntro.api.auth.security.TokenBlacklistService;
import com.zyntro.api.auth.security.ZyntroPrincipal;
import com.zyntro.api.common.exception.GlobalExceptionHandler;
import com.zyntro.api.media.dto.PresignUploadResponse;
import com.zyntro.api.media.service.MediaStorageService;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = AdminMediaController.class)
@Import({SecurityConfig.class, GlobalExceptionHandler.class, JwtAuthenticationFilter.class})
@EnableConfigurationProperties({CorsProperties.class, JwtProperties.class})
@TestPropertySource(properties = {
        "JWT_SECRET=zyntro-unit-test-secret-key-must-be-at-least-256-bits-long-12345",
        "POSTGRES_PASSWORD=test",
        "MONGO_PASSWORD=test",
        "REDIS_PASSWORD=test",
        "ZYNTRO_SMS_PROVIDER=mock"
})
class AdminMediaControllerTest {

    private static final String VALID_BODY = """
            {"filename":"phone.png","contentType":"image/png","fileSizeBytes":45000}
            """;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private MediaStorageService mediaStorageService;
    @MockitoBean
    private JwtService jwtService;
    @MockitoBean
    private TokenBlacklistService tokenBlacklistService;

    @Test
    void enforcesRbacCsrfAndIssuesPresignedUploadForCatalogManager() throws Exception {
        mockMvc.perform(post("/api/v1/admin/media/presign")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BODY))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("UNAUTHORIZED"));

        ZyntroPrincipal customer = new ZyntroPrincipal(
                UUID.randomUUID(), Role.CUSTOMER, "jti-c", Instant.now().plusSeconds(600), Instant.now()
        );
        when(jwtService.parseAccessToken("cust-jwt")).thenReturn(customer);
        when(tokenBlacklistService.isBlacklisted("jti-c")).thenReturn(false);
        when(tokenBlacklistService.isRevokedForUser(customer.userId(), customer.issuedAt())).thenReturn(false);

        mockMvc.perform(post("/api/v1/admin/media/presign")
                        .header("Authorization", "Bearer cust-jwt")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BODY))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("FORBIDDEN"));

        mockMvc.perform(post("/api/v1/admin/media/presign")
                        .cookie(new Cookie(JwtAuthenticationFilter.ACCESS_COOKIE_NAME, "adm-jwt"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BODY))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("CSRF_REQUIRED"));

        ZyntroPrincipal manager = new ZyntroPrincipal(
                UUID.randomUUID(), Role.CATALOG_MANAGER, "jti-m", Instant.now().plusSeconds(600), Instant.now()
        );
        when(jwtService.parseAccessToken("mgr-jwt")).thenReturn(manager);
        when(tokenBlacklistService.isBlacklisted("jti-m")).thenReturn(false);
        when(tokenBlacklistService.isRevokedForUser(manager.userId(), manager.issuedAt())).thenReturn(false);
        when(mediaStorageService.createPresignedUpload(any())).thenReturn(new PresignUploadResponse(
                "products/uploads/2026/12/uuid.png",
                "http://localhost:9000/zyntro-media/products/uploads/2026/12/uuid.png?sig=abc",
                "http://localhost:9000/zyntro-media/products/uploads/2026/12/uuid.png",
                "image/png",
                45000L,
                Instant.now().plusSeconds(300),
                Map.of("Content-Type", "image/png")
        ));

        mockMvc.perform(post("/api/v1/admin/media/presign")
                        .header("Authorization", "Bearer mgr-jwt")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.objectKey").value("products/uploads/2026/12/uuid.png"));
    }
}
