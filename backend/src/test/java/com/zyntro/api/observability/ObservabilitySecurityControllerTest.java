package com.zyntro.api.observability;

import com.zyntro.api.admin.controller.AdminSystemHealthController;
import com.zyntro.api.admin.dto.AdminSystemHealthDto;
import com.zyntro.api.admin.dto.AdminSystemHealthDto.ComponentHealthDto;
import com.zyntro.api.admin.service.AdminSystemHealthService;
import com.zyntro.api.auth.config.CorsProperties;
import com.zyntro.api.auth.config.JwtProperties;
import com.zyntro.api.auth.config.SecurityConfig;
import com.zyntro.api.auth.domain.Role;
import com.zyntro.api.auth.security.JwtAuthenticationFilter;
import com.zyntro.api.auth.security.JwtService;
import com.zyntro.api.auth.security.TokenBlacklistService;
import com.zyntro.api.auth.security.ZyntroPrincipal;
import com.zyntro.api.common.exception.GlobalExceptionHandler;
import com.zyntro.api.media.config.MediaProperties;
import com.zyntro.api.media.controller.AdminMediaController;
import com.zyntro.api.media.dto.MediaUploadResponse;
import com.zyntro.api.media.service.MediaStorageService;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.hamcrest.Matchers.matchesPattern;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {
        AdminSystemHealthController.class,
        AdminMediaController.class
})
@Import({
        SecurityConfig.class,
        GlobalExceptionHandler.class,
        JwtAuthenticationFilter.class,
        PrometheusScrapeAuthFilter.class,
        RequestCorrelationFilter.class,
        ObservabilitySecurityControllerTest.FakePrometheusEndpoint.class
})
@EnableConfigurationProperties({CorsProperties.class, JwtProperties.class, ObservabilityProperties.class, MediaProperties.class})
@TestPropertySource(properties = {
        "JWT_SECRET=zyntro-unit-test-secret-key-must-be-at-least-256-bits-long-12345",
        "POSTGRES_PASSWORD=test",
        "MONGO_PASSWORD=test",
        "REDIS_PASSWORD=test",
        "MINIO_PASSWORD=test",
        "ZYNTRO_SMS_PROVIDER=mock",
        "PROMETHEUS_SCRAPE_TOKEN=test-scrape-secret-token"
})
class ObservabilitySecurityControllerTest {

    @RestController
    static class FakePrometheusEndpoint {
        @GetMapping({"/actuator/prometheus", "/actuator/prometheus/"})
        String scrape() {
            return "zyntro_test_metric 1.0\n";
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean private AdminSystemHealthService adminSystemHealthService;
    @MockitoBean private MediaStorageService mediaStorageService;
    @MockitoBean private JwtService jwtService;
    @MockitoBean private TokenBlacklistService tokenBlacklistService;

    @BeforeEach
    void setupTokens() {
        registerToken("cust-jwt", Role.CUSTOMER);
        registerToken("supp-jwt", Role.SUPPORT);
        registerToken("cat-jwt", Role.CATALOG_MANAGER);
        registerToken("adm-jwt", Role.SUPER_ADMIN);

        when(adminSystemHealthService.getSystemHealth()).thenReturn(new AdminSystemHealthDto(
                "UP",
                "0.1.0-SNAPSHOT",
                List.of("test"),
                120L,
                1024L,
                4096L,
                Map.of(
                        "postgres", new ComponentHealthDto("UP", 2L),
                        "mongodb", new ComponentHealthDto("UP", 3L),
                        "redis", new ComponentHealthDto("UP", 1L),
                        "typesense", new ComponentHealthDto("UP", 4L),
                        "mediaStorage", new ComponentHealthDto("UP", 5L)
                ),
                Instant.now()
        ));

        when(mediaStorageService.uploadSanitizedImage(any())).thenReturn(new MediaUploadResponse(
                "products/uploads/2026/12/sample.jpg",
                "http://localhost:9000/zyntro-media/products/uploads/2026/12/sample.jpg",
                "image/jpeg",
                1234L,
                100,
                100,
                true
        ));
    }

    private void registerToken(String token, Role role) {
        ZyntroPrincipal principal = new ZyntroPrincipal(
                UUID.randomUUID(),
                role,
                "jti-" + token,
                Instant.now().plusSeconds(900),
                Instant.now()
        );
        when(jwtService.parseAccessToken(token)).thenReturn(principal);
        when(tokenBlacklistService.isBlacklisted(principal.jti())).thenReturn(false);
        when(tokenBlacklistService.isRevokedForUser(principal.userId(), principal.issuedAt())).thenReturn(false);
    }

    @Test
    void prometheusEndpointEnforcesScrapeTokenOrSuperAdmin() throws Exception {
        mockMvc.perform(get("/actuator/prometheus"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/actuator/prometheus").header("Authorization", "Bearer wrong-token"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/actuator/prometheus").header("Authorization", "Bearer cust-jwt"))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/actuator/prometheus").header("Authorization", "Bearer test-scrape-secret-token"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/actuator/prometheus/").header("Authorization", "Bearer test-scrape-secret-token"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/actuator/prometheus").header("Authorization", "Bearer adm-jwt"))
                .andExpect(status().isOk());
    }

    @Test
    void requestCorrelationFilterEchoesValidIdAndSanitizesMalformedId() throws Exception {
        mockMvc.perform(get("/actuator/prometheus")
                        .header("Authorization", "Bearer test-scrape-secret-token")
                        .header("X-Request-Id", "req-valid_123.abc"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Request-Id", "req-valid_123.abc"));

        mockMvc.perform(get("/actuator/prometheus")
                        .header("Authorization", "Bearer test-scrape-secret-token")
                        .header("X-Request-Id", "bad\r\nInjected-Header: 1"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Request-Id", matchesPattern("^[0-9a-f-]{36}$")));
    }

    @Test
    void adminSystemHealthRestrictedToSuperAdmin() throws Exception {
        mockMvc.perform(get("/api/v1/admin/system/health").header("Authorization", "Bearer cust-jwt"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/admin/system/health").header("Authorization", "Bearer supp-jwt"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/admin/system/health").header("Authorization", "Bearer cat-jwt"))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/admin/system/health").header("Authorization", "Bearer adm-jwt"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.overallStatus").value("UP"))
                .andExpect(jsonPath("$.data.components.postgres.status").value("UP"));
    }

    @Test
    void adminMediaUploadEnforcesRbacAndCsrfForCookieAuth() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "photo.jpg", "image/jpeg", new byte[]{1, 2, 3});

        mockMvc.perform(multipart("/api/v1/admin/media/upload").file(file)
                        .header("Authorization", "Bearer cust-jwt"))
                .andExpect(status().isForbidden());

        mockMvc.perform(multipart("/api/v1/admin/media/upload").file(file)
                        .header("Authorization", "Bearer supp-jwt"))
                .andExpect(status().isForbidden());

        mockMvc.perform(multipart("/api/v1/admin/media/upload").file(file)
                        .cookie(new Cookie(JwtAuthenticationFilter.ACCESS_COOKIE_NAME, "cat-jwt")))
                .andExpect(status().isForbidden());

        mockMvc.perform(multipart("/api/v1/admin/media/upload").file(file)
                        .cookie(new Cookie(JwtAuthenticationFilter.ACCESS_COOKIE_NAME, "cat-jwt"))
                        .header("X-Requested-With", "XMLHttpRequest"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.exifStripped").value(true));
    }
}
