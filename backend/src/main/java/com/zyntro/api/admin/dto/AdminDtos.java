package com.zyntro.api.admin.dto;

import com.zyntro.api.admin.domain.AdminAuditLog;
import com.zyntro.api.auth.domain.Role;
import com.zyntro.api.payment.domain.InstallmentPlan;
import com.zyntro.api.user.domain.User;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class AdminDtos {

    private AdminDtos() {
    }

    public record AdminAuditLogDto(
            UUID id,
            UUID actorUserId,
            String actorEmail,
            String actorRole,
            String action,
            String entityType,
            String entityId,
            Map<String, Object> beforeSnapshot,
            Map<String, Object> afterSnapshot,
            String ipAddress,
            Instant createdAt
    ) {
        public static AdminAuditLogDto from(AdminAuditLog log) {
            return new AdminAuditLogDto(
                    log.getId(),
                    log.getActorUserId(),
                    log.getActorEmail(),
                    log.getActorRole(),
                    log.getAction(),
                    log.getEntityType(),
                    log.getEntityId(),
                    log.getBeforeSnapshot(),
                    log.getAfterSnapshot(),
                    log.getIpAddress(),
                    log.getCreatedAt()
            );
        }
    }

    public record DailyAnalyticsPointDto(
            String date,
            long orderCount,
            BigDecimal gmvEgp
    ) {
    }

    public record TopSkuMetricDto(
            String sku,
            String productTitleEn,
            String productTitleAr,
            long unitsSold,
            BigDecimal revenueEgp
    ) {
    }

    public record AdminAnalyticsOverviewDto(
            int days,
            BigDecimal totalGmvEgp,
            long totalOrders,
            long pendingConfirmationOrders,
            long awaitingPaymentOrders,
            long deliveredOrders,
            long cancelledOrders,
            long paidOnlineOrders,
            long lowStockSkuCount,
            long activeCustomersCount,
            List<DailyAnalyticsPointDto> dailySeries,
            List<TopSkuMetricDto> topSkus
    ) {
    }

    public record AdminInventorySkuDto(
            String sku,
            UUID productId,
            String productTitleEn,
            String productTitleAr,
            int availableQty,
            int reservedQty,
            long version,
            Instant updatedAt
    ) {
    }

    public record AdminInventoryAdjustRequest(
            @NotNull @Min(0) @Max(1_000_000) Integer availableQty,
            @NotNull Long version,
            @NotBlank @Size(max = 300) String reason
    ) {
    }

    public record AdminUserDto(
            UUID id,
            String email,
            String fullName,
            String phoneE164,
            Role role,
            boolean emailVerified,
            boolean phoneVerified,
            boolean active,
            Instant createdAt
    ) {
        public static AdminUserDto from(User u) {
            return new AdminUserDto(
                    u.getId(),
                    u.getEmail(),
                    u.getFullName(),
                    u.getPhone(),
                    u.getRole(),
                    u.isEmailVerified(),
                    u.isPhoneVerified(),
                    !u.isDeleted(),
                    u.getCreatedAt()
            );
        }
    }

    public record AdminUpdateUserRoleRequest(
            @NotNull Role role,
            @NotBlank @Size(max = 300) String reason
    ) {
    }

    public record AdminInstallmentPlanDto(
            UUID id,
            String planCode,
            String providerCode,
            String providerNameEn,
            String providerNameAr,
            String providerType,
            int months,
            BigDecimal interestRatePercent,
            BigDecimal adminFeePercent,
            BigDecimal downPaymentPercent,
            BigDecimal minOrderAmountEgp,
            BigDecimal maxOrderAmountEgp,
            boolean featured,
            boolean active,
            int sortOrder,
            Instant createdAt,
            Instant updatedAt
    ) {
        public static AdminInstallmentPlanDto from(InstallmentPlan p) {
            return new AdminInstallmentPlanDto(
                    p.getId(),
                    p.getPlanCode(),
                    p.getProviderCode(),
                    p.getProviderNameEn(),
                    p.getProviderNameAr(),
                    p.getProviderType(),
                    p.getTenureMonths(),
                    p.getAnnualInterestRate(),
                    p.getAdminFeePct(),
                    p.getDownPaymentPct(),
                    p.getMinAmount(),
                    p.getMaxAmount(),
                    p.isFeatured(),
                    p.isActive(),
                    p.getSortOrder(),
                    p.getCreatedAt(),
                    p.getUpdatedAt()
            );
        }
    }

    public record AdminInstallmentPlanRequest(
            @Size(max = 64) String planCode,
            @NotBlank @Size(max = 32) String providerCode,
            @NotBlank @Size(max = 120) String providerNameEn,
            @NotBlank @Size(max = 120) String providerNameAr,
            @Size(max = 16) String providerType,
            @NotNull @Min(1) @Max(120) Integer months,
            @NotNull @DecimalMin("0.00") @DecimalMax("200.00") BigDecimal interestRatePercent,
            @NotNull @DecimalMin("0.00") @DecimalMax("100.00") BigDecimal adminFeePercent,
            @DecimalMin("0.00") @DecimalMax("99.99") BigDecimal downPaymentPercent,
            @NotNull @DecimalMin("0.00") @DecimalMax("10000000.00") BigDecimal minOrderAmountEgp,
            @DecimalMin("0.01") @DecimalMax("10000000.00") BigDecimal maxOrderAmountEgp,
            Boolean featured,
            @NotNull Boolean active,
            @NotNull Integer sortOrder
    ) {
    }

    public record AdminInstallmentActiveRequest(
            @NotNull Boolean active
    ) {
    }
}
