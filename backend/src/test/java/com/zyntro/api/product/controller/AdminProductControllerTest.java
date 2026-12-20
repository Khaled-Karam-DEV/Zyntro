package com.zyntro.api.product.controller;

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
import com.zyntro.api.product.domain.ProductStatus;
import com.zyntro.api.product.domain.RatingSummary;
import com.zyntro.api.product.dto.AdminProductDto;
import com.zyntro.api.product.service.ProductService;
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

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = AdminProductController.class)
@Import({SecurityConfig.class, GlobalExceptionHandler.class, JwtAuthenticationFilter.class})
@EnableConfigurationProperties({CorsProperties.class, JwtProperties.class})
@TestPropertySource(properties = {
        "JWT_SECRET=zyntro-unit-test-secret-key-must-be-at-least-256-bits-long-12345",
        "POSTGRES_PASSWORD=test",
        "MONGO_PASSWORD=test",
        "REDIS_PASSWORD=test",
        "ZYNTRO_SMS_PROVIDER=mock"
})
class AdminProductControllerTest {

    private static final String VALID_PRODUCT_JSON = """
            {
              "slug": "iphone-16-pro",
              "categoryId": "cat-5g",
              "brandId": "brand-apple",
              "nameEn": "iPhone 16 Pro",
              "nameAr": "iPhone 16 Pro",
              "status": "DRAFT",
              "featured": true,
              "gallery": [],
              "variants": [
                {
                  "sku": "IPH16-256",
                  "price": 56999.00,
                  "stockQuantity": 10,
                  "active": true,
                  "defaultVariant": true,
                  "options": []
                }
              ],
              "specs": {}
            }
            """;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ProductService productService;
    @MockitoBean
    private AdminAuditService adminAuditService;
    @MockitoBean
    private JwtService jwtService;
    @MockitoBean
    private TokenBlacklistService tokenBlacklistService;

    @Test
    void enforcesAdminRbacCreateAndOptimisticLockStatusToggle() throws Exception {
        mockMvc.perform(post("/api/v1/admin/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_PRODUCT_JSON))
                .andExpect(status().isUnauthorized());

        ZyntroPrincipal customer = new ZyntroPrincipal(
                UUID.randomUUID(), Role.CUSTOMER, "jti-c", Instant.now().plusSeconds(600), Instant.now()
        );
        when(jwtService.parseAccessToken("cust-jwt")).thenReturn(customer);
        when(tokenBlacklistService.isBlacklisted("jti-c")).thenReturn(false);
        when(tokenBlacklistService.isRevokedForUser(customer.userId(), customer.issuedAt())).thenReturn(false);

        mockMvc.perform(post("/api/v1/admin/products")
                        .header("Authorization", "Bearer cust-jwt")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_PRODUCT_JSON))
                .andExpect(status().isForbidden());

        ZyntroPrincipal manager = new ZyntroPrincipal(
                UUID.randomUUID(), Role.CATALOG_MANAGER, "jti-m", Instant.now().plusSeconds(600), Instant.now()
        );
        when(jwtService.parseAccessToken("mgr-jwt")).thenReturn(manager);
        when(tokenBlacklistService.isBlacklisted("jti-m")).thenReturn(false);
        when(tokenBlacklistService.isRevokedForUser(manager.userId(), manager.issuedAt())).thenReturn(false);

        when(productService.createProduct(any())).thenReturn(new AdminProductDto(
                "p1", "iphone-16-pro", List.of(), "cat-5g", List.of("cat-5g"), "brand-apple",
                null, "iPhone 16 Pro", "iPhone 16 Pro", null, null, null, null,
                ProductStatus.DRAFT, true, List.of(), List.of(), new BigDecimal("56999.00"),
                new BigDecimal("56999.00"), false, true, null, null, Map.of(), List.of(), null,
                RatingSummary.empty(), Instant.now(), Instant.now(), 0L
        ));

        mockMvc.perform(post("/api/v1/admin/products")
                        .header("Authorization", "Bearer mgr-jwt")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_PRODUCT_JSON))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.slug").value("iphone-16-pro"));

        when(productService.updateProductStatus(eq("p1"), any()))
                .thenThrow(new OptimisticLockingFailureException("stale version"));
        mockMvc.perform(patch("/api/v1/admin/products/p1/status")
                        .header("Authorization", "Bearer mgr-jwt")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"PUBLISHED\",\"version\":0}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("CONCURRENT_MODIFICATION"));
    }
}
