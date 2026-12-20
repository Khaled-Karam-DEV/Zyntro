package com.zyntro.api.admin.controller;

import com.zyntro.api.admin.dto.AdminDtos.AdminAnalyticsOverviewDto;
import com.zyntro.api.admin.service.AdminAnalyticsService;
import com.zyntro.api.admin.service.AdminAuditService;
import com.zyntro.api.admin.service.AdminInstallmentPlanService;
import com.zyntro.api.admin.service.AdminInventoryService;
import com.zyntro.api.admin.service.AdminUserService;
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
import com.zyntro.api.coupon.controller.AdminCouponController;
import com.zyntro.api.coupon.service.CouponService;
import com.zyntro.api.order.controller.AdminOrderController;
import com.zyntro.api.order.service.OrderService;
import com.zyntro.api.review.controller.AdminReviewController;
import com.zyntro.api.review.service.ProductReviewService;
import com.zyntro.api.storefront.controller.AdminStorefrontController;
import com.zyntro.api.storefront.service.HomepageService;
import com.zyntro.api.storefront.service.MegaMenuService;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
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
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {
        AdminAuditController.class,
        AdminAnalyticsController.class,
        AdminInventoryController.class,
        AdminUserController.class,
        AdminInstallmentPlanController.class,
        AdminOrderController.class,
        AdminReviewController.class,
        AdminStorefrontController.class,
        AdminCouponController.class
})
@Import({SecurityConfig.class, GlobalExceptionHandler.class, JwtAuthenticationFilter.class})
@EnableConfigurationProperties({CorsProperties.class, JwtProperties.class})
@TestPropertySource(properties = {
        "JWT_SECRET=zyntro-unit-test-secret-key-must-be-at-least-256-bits-long-12345",
        "POSTGRES_PASSWORD=test",
        "MONGO_PASSWORD=test",
        "REDIS_PASSWORD=test",
        "ZYNTRO_SMS_PROVIDER=mock"
})
class AdminRbacMatrixControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean private AdminAuditService adminAuditService;
    @MockitoBean private AdminAnalyticsService adminAnalyticsService;
    @MockitoBean private AdminInventoryService adminInventoryService;
    @MockitoBean private AdminUserService adminUserService;
    @MockitoBean private AdminInstallmentPlanService adminInstallmentPlanService;
    @MockitoBean private OrderService orderService;
    @MockitoBean private ProductReviewService productReviewService;
    @MockitoBean private HomepageService homepageService;
    @MockitoBean private MegaMenuService megaMenuService;
    @MockitoBean private CouponService couponService;
    @MockitoBean private JwtService jwtService;
    @MockitoBean private TokenBlacklistService tokenBlacklistService;

    @BeforeEach
    void setupTokensAndStubs() {
        registerToken("cust-jwt", Role.CUSTOMER);
        registerToken("supp-jwt", Role.SUPPORT);
        registerToken("cat-jwt", Role.CATALOG_MANAGER);
        registerToken("adm-jwt", Role.SUPER_ADMIN);

        when(adminAuditService.listAuditLogs(any(), any(), any(), any(), any(), anyInt(), anyInt()))
                .thenReturn(emptyPage());
        when(adminInventoryService.listLowStock(anyInt(), anyInt(), anyInt()))
                .thenReturn(emptyPage());
        when(adminUserService.listUsers(any(), any(), anyInt(), anyInt()))
                .thenReturn(emptyPage());
        when(orderService.listAdminOrders(any(), anyInt(), anyInt(), any()))
                .thenReturn(emptyPage());
        when(productReviewService.listAdminReviews(any(), any(), any(), anyInt(), anyInt()))
                .thenReturn(emptyPage());
        when(adminInstallmentPlanService.listAll()).thenReturn(List.of());
        when(homepageService.listAllBanners(any())).thenReturn(List.of());
        when(homepageService.listAllDeals(any())).thenReturn(List.of());
        when(couponService.listAllAdmin()).thenReturn(List.of());
        when(adminAnalyticsService.getOverview(anyInt())).thenReturn(new AdminAnalyticsOverviewDto(
                30, BigDecimal.ZERO.setScale(2), 0, 0, 0, 0, 0, 0, 0, 0, List.of(), List.of()
        ));
    }

    @Test
    void customerIsForbiddenEverywhere() throws Exception {
        mockMvc.perform(get("/api/v1/admin/orders").header("Authorization", "Bearer cust-jwt"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/admin/reviews").header("Authorization", "Bearer cust-jwt"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/admin/inventory/low-stock").header("Authorization", "Bearer cust-jwt"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/admin/users").header("Authorization", "Bearer cust-jwt"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/admin/audit-logs").header("Authorization", "Bearer cust-jwt"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/admin/analytics/overview").header("Authorization", "Bearer cust-jwt"))
                .andExpect(status().isForbidden());
    }

    @Test
    void supportCanAccessOrdersAndReviewModerationOnly() throws Exception {
        UUID reviewId = UUID.randomUUID();
        mockMvc.perform(get("/api/v1/admin/orders").header("Authorization", "Bearer supp-jwt"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/admin/reviews").header("Authorization", "Bearer supp-jwt"))
                .andExpect(status().isOk());
        mockMvc.perform(patch("/api/v1/admin/reviews/" + reviewId + "/moderation")
                        .header("Authorization", "Bearer supp-jwt")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"HIDDEN\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(patch("/api/v1/admin/reviews/" + reviewId + "/verify")
                        .header("Authorization", "Bearer supp-jwt")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"verifiedPurchase\":true}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/admin/inventory/low-stock").header("Authorization", "Bearer supp-jwt"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/admin/coupons").header("Authorization", "Bearer supp-jwt"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/admin/users").header("Authorization", "Bearer supp-jwt"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/admin/audit-logs").header("Authorization", "Bearer supp-jwt"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/admin/analytics/overview").header("Authorization", "Bearer supp-jwt"))
                .andExpect(status().isForbidden());
    }

    @Test
    void catalogManagerBlockedFromOrdersUsersAuditAnalyticsAndInstallments() throws Exception {
        mockMvc.perform(get("/api/v1/admin/inventory/low-stock").header("Authorization", "Bearer cat-jwt"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/admin/banners").header("Authorization", "Bearer cat-jwt"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/admin/deals").header("Authorization", "Bearer cat-jwt"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/admin/coupons").header("Authorization", "Bearer cat-jwt"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/admin/orders").header("Authorization", "Bearer cat-jwt"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/admin/users").header("Authorization", "Bearer cat-jwt"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/admin/audit-logs").header("Authorization", "Bearer cat-jwt"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/admin/analytics/overview").header("Authorization", "Bearer cat-jwt"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/admin/installment-plans").header("Authorization", "Bearer cat-jwt"))
                .andExpect(status().isForbidden());
    }

    @Test
    void superAdminCanAccessEverythingAndCookieMutationRequiresCsrfHeader() throws Exception {
        mockMvc.perform(get("/api/v1/admin/audit-logs").header("Authorization", "Bearer adm-jwt"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/admin/analytics/overview?days=30").header("Authorization", "Bearer adm-jwt"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.days").value(30));
        mockMvc.perform(get("/api/v1/admin/users").header("Authorization", "Bearer adm-jwt"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/admin/installment-plans").header("Authorization", "Bearer adm-jwt"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/admin/orders").header("Authorization", "Bearer adm-jwt"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/admin/inventory/low-stock").header("Authorization", "Bearer adm-jwt"))
                .andExpect(status().isOk());

        mockMvc.perform(patch("/api/v1/admin/users/" + UUID.randomUUID() + "/role")
                        .cookie(new Cookie(JwtAuthenticationFilter.ACCESS_COOKIE_NAME, "adm-jwt"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"SUPPORT\",\"reason\":\"test\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("CSRF_REQUIRED"));

        mockMvc.perform(patch("/api/v1/admin/coupons/" + UUID.randomUUID() + "/active")
                        .header("Authorization", "Bearer adm-jwt")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
    }

    private static <T> PagedResponse<T> emptyPage() {
        return new PagedResponse<>(List.of(), 0, 20, 0, 0, false, false);
    }

    private void registerToken(String token, Role role) {
        UUID id = UUID.randomUUID();
        String jti = "jti-" + token;
        ZyntroPrincipal principal = new ZyntroPrincipal(id, role, jti, Instant.now().plusSeconds(600), Instant.now());
        when(jwtService.parseAccessToken(token)).thenReturn(principal);
        when(tokenBlacklistService.isBlacklisted(jti)).thenReturn(false);
        when(tokenBlacklistService.isRevokedForUser(id, principal.issuedAt())).thenReturn(false);
    }
}
