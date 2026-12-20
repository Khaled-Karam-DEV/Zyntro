package com.zyntro.api.review.controller;

import com.zyntro.api.admin.service.AdminAuditService;
import com.zyntro.api.auth.config.CorsProperties;
import com.zyntro.api.auth.config.JwtProperties;
import com.zyntro.api.auth.config.SecurityConfig;
import com.zyntro.api.auth.domain.Role;
import com.zyntro.api.auth.security.JwtAuthenticationFilter;
import com.zyntro.api.auth.security.JwtService;
import com.zyntro.api.auth.security.TokenBlacklistService;
import com.zyntro.api.auth.security.ZyntroPrincipal;
import com.zyntro.api.common.api.PagedResponse;
import com.zyntro.api.common.exception.GlobalExceptionHandler;
import com.zyntro.api.product.dto.ProductDetailDto;
import com.zyntro.api.review.domain.ReviewStatus;
import com.zyntro.api.review.dto.AdminReviewDto;
import com.zyntro.api.review.dto.ProductReviewDto;
import com.zyntro.api.review.dto.ProductReviewsPageDto;
import com.zyntro.api.review.service.ProductReviewService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {ProductReviewController.class, AdminReviewController.class})
@Import({SecurityConfig.class, GlobalExceptionHandler.class, JwtAuthenticationFilter.class})
@EnableConfigurationProperties({CorsProperties.class, JwtProperties.class})
@TestPropertySource(properties = {
        "JWT_SECRET=zyntro-unit-test-secret-key-must-be-at-least-256-bits-long-12345",
        "POSTGRES_PASSWORD=test",
        "MONGO_PASSWORD=test",
        "REDIS_PASSWORD=test",
        "ZYNTRO_SMS_PROVIDER=mock"
})
class ProductReviewControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ProductReviewService reviewService;
    @MockitoBean
    private AdminAuditService adminAuditService;
    @MockitoBean
    private JwtService jwtService;
    @MockitoBean
    private TokenBlacklistService tokenBlacklistService;

    @Test
    void enforcesPublicReadCustomerSubmitAndAdminVerifyToggle() throws Exception {
        when(reviewService.listPublicReviews("iphone-16-pro", false, null, "newest", "en", 0, 10, null))
                .thenReturn(new ProductReviewsPageDto(
                        new ProductDetailDto.RatingSummaryDto(new BigDecimal("4.50"), 2, 1, Map.of(5, 1, 4, 1)),
                        new PagedResponse<>(List.of(), 0, 10, 0, 0, false, false),
                        null
                ));

        mockMvc.perform(get("/api/v1/products/iphone-16-pro/reviews"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.summary.averageRating").value(4.5));

        String reviewJson = """
                {"rating":5,"title":"Great","comment":"Love the camera and screen."}
                """;
        mockMvc.perform(post("/api/v1/products/iphone-16-pro/reviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reviewJson))
                .andExpect(status().isUnauthorized());

        ZyntroPrincipal customer = new ZyntroPrincipal(
                UUID.randomUUID(), Role.CUSTOMER, "jti-c", Instant.now().plusSeconds(600), Instant.now()
        );
        when(jwtService.parseAccessToken("cust-jwt")).thenReturn(customer);
        when(tokenBlacklistService.isBlacklisted("jti-c")).thenReturn(false);
        when(tokenBlacklistService.isRevokedForUser(customer.userId(), customer.issuedAt())).thenReturn(false);

        when(reviewService.createReview(eq("iphone-16-pro"), any(), any())).thenReturn(
                new ProductReviewDto("r1", "p1", "Karim", 5, "Great", "Love it.", false, true, Instant.now(), Instant.now())
        );
        mockMvc.perform(post("/api/v1/products/iphone-16-pro/reviews")
                        .header("Authorization", "Bearer cust-jwt")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reviewJson))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.verifiedPurchase").value(false));

        UUID revId = UUID.randomUUID();
        mockMvc.perform(patch("/api/v1/admin/reviews/" + revId + "/verify")
                        .header("Authorization", "Bearer cust-jwt")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"verifiedPurchase\":true}"))
                .andExpect(status().isForbidden());

        ZyntroPrincipal manager = new ZyntroPrincipal(
                UUID.randomUUID(), Role.CATALOG_MANAGER, "jti-m", Instant.now().plusSeconds(600), Instant.now()
        );
        when(jwtService.parseAccessToken("mgr-jwt")).thenReturn(manager);
        when(tokenBlacklistService.isBlacklisted("jti-m")).thenReturn(false);
        when(tokenBlacklistService.isRevokedForUser(manager.userId(), manager.issuedAt())).thenReturn(false);
        when(reviewService.setVerifiedPurchase(eq(revId), any())).thenReturn(
                new AdminReviewDto(revId.toString(), "p1", "u1", "Karim", 5, "Great", "Love it.", true, ReviewStatus.PUBLISHED, Instant.now(), Instant.now())
        );

        mockMvc.perform(patch("/api/v1/admin/reviews/" + revId + "/verify")
                        .header("Authorization", "Bearer mgr-jwt")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"verifiedPurchase\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.verifiedPurchase").value(true));
    }
}
