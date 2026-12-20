package com.zyntro.api.storefront.controller;

import com.zyntro.api.admin.service.AdminAuditService;
import com.zyntro.api.auth.config.CorsProperties;
import com.zyntro.api.auth.config.JwtProperties;
import com.zyntro.api.auth.config.SecurityConfig;
import com.zyntro.api.auth.domain.Role;
import com.zyntro.api.auth.security.JwtAuthenticationFilter;
import com.zyntro.api.auth.security.JwtService;
import com.zyntro.api.auth.security.TokenBlacklistService;
import com.zyntro.api.auth.security.ZyntroPrincipal;
import com.zyntro.api.common.exception.GlobalExceptionHandler;
import com.zyntro.api.storefront.dto.HeroBannerDto;
import com.zyntro.api.storefront.service.HomepageService;
import com.zyntro.api.storefront.service.MegaMenuService;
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
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = AdminStorefrontController.class)
@Import({SecurityConfig.class, GlobalExceptionHandler.class, JwtAuthenticationFilter.class})
@EnableConfigurationProperties({CorsProperties.class, JwtProperties.class})
@TestPropertySource(properties = {
        "JWT_SECRET=zyntro-unit-test-secret-key-must-be-at-least-256-bits-long-12345",
        "POSTGRES_PASSWORD=test",
        "MONGO_PASSWORD=test",
        "REDIS_PASSWORD=test",
        "ZYNTRO_SMS_PROVIDER=mock"
})
class AdminStorefrontControllerTest {

    private static final String VALID_BANNER_JSON = """
            {
              "titleEn": "Spring Sale",
              "titleAr": "تخفيضات",
              "subtitleEn": "Save big",
              "subtitleAr": "وفر أكثر",
              "imageUrl": "/images/hero.jpg",
              "ctaLabelEn": "Shop",
              "ctaLabelAr": "تسوق",
              "ctaLink": "/categories",
              "sortOrder": 1,
              "defaultBanner": false,
              "active": true
            }
            """;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private HomepageService homepageService;
    @MockitoBean
    private MegaMenuService megaMenuService;
    @MockitoBean
    private AdminAuditService adminAuditService;
    @MockitoBean
    private JwtService jwtService;
    @MockitoBean
    private TokenBlacklistService tokenBlacklistService;

    @Test
    void unauthenticatedCreateBannerReturns401() throws Exception {
        mockMvc.perform(post("/api/v1/admin/banners")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BANNER_JSON))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("UNAUTHORIZED"));
    }

    @Test
    void customerRoleCreateBannerReturns403() throws Exception {
        ZyntroPrincipal customer = new ZyntroPrincipal(
                UUID.randomUUID(), Role.CUSTOMER, "jti-cust", Instant.now().plusSeconds(600), Instant.now()
        );
        when(jwtService.parseAccessToken("cust-jwt")).thenReturn(customer);
        when(tokenBlacklistService.isBlacklisted("jti-cust")).thenReturn(false);
        when(tokenBlacklistService.isRevokedForUser(customer.userId(), customer.issuedAt())).thenReturn(false);

        mockMvc.perform(post("/api/v1/admin/banners")
                        .header("Authorization", "Bearer cust-jwt")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BANNER_JSON))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("FORBIDDEN"));
    }

    @Test
    void cookieAuthWithoutCsrfHeaderReturns403() throws Exception {
        mockMvc.perform(post("/api/v1/admin/banners")
                        .cookie(new Cookie(JwtAuthenticationFilter.ACCESS_COOKIE_NAME, "admin-jwt"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BANNER_JSON))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("CSRF_REQUIRED"));
    }

    @Test
    void superAdminCreateBannerReturns201AndRejectsUnsafeCtaLink() throws Exception {
        ZyntroPrincipal admin = new ZyntroPrincipal(
                UUID.randomUUID(), Role.SUPER_ADMIN, "jti-adm", Instant.now().plusSeconds(600), Instant.now()
        );
        when(jwtService.parseAccessToken("admin-jwt")).thenReturn(admin);
        when(tokenBlacklistService.isBlacklisted("jti-adm")).thenReturn(false);
        when(tokenBlacklistService.isRevokedForUser(admin.userId(), admin.issuedAt())).thenReturn(false);
        when(homepageService.createBanner(any())).thenReturn(
                new HeroBannerDto(UUID.randomUUID(), "Spring Sale", "Save big", "/images/hero.jpg", "Shop", "/categories", null, false)
        );

        mockMvc.perform(post("/api/v1/admin/banners")
                        .header("Authorization", "Bearer admin-jwt")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BANNER_JSON))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.title").value("Spring Sale"));

        String unsafeJson = VALID_BANNER_JSON.replace("\"/categories\"", "\"javascript:alert(1)\"");
        mockMvc.perform(post("/api/v1/admin/banners")
                        .header("Authorization", "Bearer admin-jwt")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(unsafeJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
    }
}
