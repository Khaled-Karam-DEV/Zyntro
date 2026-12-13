package com.zyntro.api.catalog.controller;

import com.zyntro.api.auth.config.CorsProperties;
import com.zyntro.api.auth.config.JwtProperties;
import com.zyntro.api.auth.config.SecurityConfig;
import com.zyntro.api.auth.domain.Role;
import com.zyntro.api.auth.security.JwtAuthenticationFilter;
import com.zyntro.api.auth.security.JwtService;
import com.zyntro.api.auth.security.TokenBlacklistService;
import com.zyntro.api.auth.security.ZyntroPrincipal;
import com.zyntro.api.catalog.dto.AdminBrandDto;
import com.zyntro.api.catalog.dto.SpecValidationResultDto;
import com.zyntro.api.catalog.service.CatalogBrandService;
import com.zyntro.api.catalog.service.CatalogCategoryService;
import com.zyntro.api.catalog.service.SpecTemplateService;
import com.zyntro.api.common.exception.GlobalExceptionHandler;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = AdminCatalogController.class)
@Import({SecurityConfig.class, GlobalExceptionHandler.class, JwtAuthenticationFilter.class})
@EnableConfigurationProperties({CorsProperties.class, JwtProperties.class})
@TestPropertySource(properties = {
        "JWT_SECRET=zyntro-unit-test-secret-key-must-be-at-least-256-bits-long-12345",
        "POSTGRES_PASSWORD=test",
        "MONGO_PASSWORD=test",
        "REDIS_PASSWORD=test",
        "ZYNTRO_SMS_PROVIDER=mock"
})
class AdminCatalogControllerTest {

    private static final String VALID_BRAND_JSON = """
            {
              "slug": "lg",
              "nameEn": "LG",
              "nameAr": "إل جي",
              "logoUrl": "/images/brands/lg.svg",
              "countryOfOrigin": "South Korea",
              "officialWarrantyEn": "2-year official warranty",
              "officialWarrantyAr": "ضمان رسمي لمدة عامين",
              "categorySlugs": ["tvs"],
              "featured": true,
              "sortOrder": 1,
              "active": true
            }
            """;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CatalogCategoryService categoryService;
    @MockitoBean
    private CatalogBrandService brandService;
    @MockitoBean
    private SpecTemplateService specTemplateService;
    @MockitoBean
    private JwtService jwtService;
    @MockitoBean
    private TokenBlacklistService tokenBlacklistService;

    @Test
    void rejectsUnauthenticatedCustomerAndMissingCsrfCookie() throws Exception {
        mockMvc.perform(post("/api/v1/admin/catalog/brands")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BRAND_JSON))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("UNAUTHORIZED"));

        ZyntroPrincipal customer = new ZyntroPrincipal(
                UUID.randomUUID(), Role.CUSTOMER, "jti-c", Instant.now().plusSeconds(600), Instant.now()
        );
        when(jwtService.parseAccessToken("cust-jwt")).thenReturn(customer);
        when(tokenBlacklistService.isBlacklisted("jti-c")).thenReturn(false);
        when(tokenBlacklistService.isRevokedForUser(customer.userId(), customer.issuedAt())).thenReturn(false);

        mockMvc.perform(post("/api/v1/admin/catalog/brands")
                        .header("Authorization", "Bearer cust-jwt")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BRAND_JSON))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("FORBIDDEN"));

        mockMvc.perform(post("/api/v1/admin/catalog/brands")
                        .cookie(new Cookie(JwtAuthenticationFilter.ACCESS_COOKIE_NAME, "adm-jwt"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BRAND_JSON))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("CSRF_REQUIRED"));
    }

    @Test
    void catalogManagerCrudUrlValidationOptimisticLockAndSpecDryRun() throws Exception {
        ZyntroPrincipal manager = new ZyntroPrincipal(
                UUID.randomUUID(), Role.CATALOG_MANAGER, "jti-m", Instant.now().plusSeconds(600), Instant.now()
        );
        when(jwtService.parseAccessToken("mgr-jwt")).thenReturn(manager);
        when(tokenBlacklistService.isBlacklisted("jti-m")).thenReturn(false);
        when(tokenBlacklistService.isRevokedForUser(manager.userId(), manager.issuedAt())).thenReturn(false);

        when(brandService.createBrand(any())).thenReturn(new AdminBrandDto(
                "b1", "lg", "LG", "إل جي", "/images/brands/lg.svg", "South Korea",
                "2-year official warranty", "ضمان رسمي لمدة عامين", List.of("tvs"),
                0, true, 1, true, Instant.now(), Instant.now(), 0L
        ));

        mockMvc.perform(post("/api/v1/admin/catalog/brands")
                        .header("Authorization", "Bearer mgr-jwt")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BRAND_JSON))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.slug").value("lg"));

        String unsafeLogo = VALID_BRAND_JSON.replace("\"/images/brands/lg.svg\"", "\"javascript:alert(1)\"");
        mockMvc.perform(post("/api/v1/admin/catalog/brands")
                        .header("Authorization", "Bearer mgr-jwt")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(unsafeLogo))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));

        when(brandService.updateBrand(eq("b1"), any()))
                .thenThrow(new OptimisticLockingFailureException("stale version"));
        mockMvc.perform(put("/api/v1/admin/catalog/brands/b1")
                        .header("Authorization", "Bearer mgr-jwt")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BRAND_JSON))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("CONCURRENT_MODIFICATION"));

        when(categoryService.validateCategorySpecs(eq("phones"), any()))
                .thenReturn(new SpecValidationResultDto(
                        true, "phones", "smartphone-specs", 1, null, Map.of(), List.of()
                ));
        mockMvc.perform(post("/api/v1/admin/catalog/categories/phones/validate-specs")
                        .header("Authorization", "Bearer mgr-jwt")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"specs\":{\"ram_gb\":12},\"strict\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.valid").value(true));
    }
}
