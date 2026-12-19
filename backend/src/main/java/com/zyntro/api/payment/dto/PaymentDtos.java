package com.zyntro.api.payment.dto;

import com.zyntro.api.order.domain.Order;
import com.zyntro.api.order.domain.OrderStatus;
import com.zyntro.api.order.domain.PaymentMethod;
import com.zyntro.api.order.domain.PaymentStatus;
import com.zyntro.api.payment.domain.PaymentProviderCode;
import com.zyntro.api.payment.domain.PaymentTransaction;
import com.zyntro.api.payment.domain.PaymentTransactionStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class PaymentDtos {

    private PaymentDtos() {
    }

    public record InstallmentPlanDto(
            String planCode,
            String providerCode,
            String providerName,
            String providerType,
            int tenureMonths,
            boolean zeroInterest,
            boolean featured,
            BigDecimal annualInterestRate,
            BigDecimal adminFeePct,
            BigDecimal downPaymentPct,
            BigDecimal downPayment,
            BigDecimal financedPrincipal,
            BigDecimal adminFee,
            BigDecimal interestTotal,
            BigDecimal monthlyAmount,
            BigDecimal totalPayable,
            BigDecimal minAmount,
            BigDecimal maxAmount
    ) {
    }

    public record InstallmentCalculationResponseDto(
            BigDecimal principalAmount,
            String currency,
            boolean eligible,
            BigDecimal lowestMonthlyAmount,
            BigDecimal lowestZeroInterestMonthlyAmount,
            int maxZeroInterestMonths,
            List<Integer> availableTenures,
            List<InstallmentPlanDto> plans
    ) {
    }

    public record OrderInstallmentSnapshotDto(
            String planCode,
            String providerCode,
            String providerName,
            String providerType,
            Integer tenureMonths,
            BigDecimal annualInterestRate,
            BigDecimal downPayment,
            BigDecimal adminFee,
            BigDecimal interestTotal,
            BigDecimal monthlyAmount,
            BigDecimal totalPayable
    ) {
        public static OrderInstallmentSnapshotDto fromOrder(Order o) {
            if (o == null || o.getInstallmentPlanCode() == null || o.getInstallmentPlanCode().isBlank()) {
                return null;
            }
            return new OrderInstallmentSnapshotDto(
                    o.getInstallmentPlanCode(),
                    o.getInstallmentProviderCode(),
                    o.getInstallmentProviderName(),
                    o.getInstallmentProviderType(),
                    o.getInstallmentTenureMonths(),
                    o.getInstallmentAnnualRate(),
                    o.getInstallmentDownPayment(),
                    o.getInstallmentAdminFee(),
                    o.getInstallmentInterestTotal(),
                    o.getInstallmentMonthlyAmount(),
                    o.getInstallmentTotalPayable()
            );
        }
    }

    public record ActivePaymentSessionDto(
            UUID transactionId,
            PaymentProviderCode provider,
            String sessionId,
            String checkoutUrl,
            BigDecimal amount,
            String currency,
            PaymentTransactionStatus status,
            Instant expiresAt
    ) {
        public static ActivePaymentSessionDto fromTransaction(PaymentTransaction txn) {
            if (txn == null) {
                return null;
            }
            return new ActivePaymentSessionDto(
                    txn.getId(),
                    txn.getProvider(),
                    txn.getProviderSessionId(),
                    txn.getCheckoutUrl(),
                    txn.getAmount(),
                    txn.getCurrency(),
                    txn.getStatus(),
                    txn.getExpiresAt()
            );
        }
    }

    public record OrderPaymentStatusDto(
            UUID orderId,
            String orderNumber,
            OrderStatus orderStatus,
            PaymentMethod paymentMethod,
            PaymentStatus paymentStatus,
            String paymentProvider,
            BigDecimal grandTotal,
            String currency,
            Instant reservationExpiresAt,
            Instant paidAt,
            boolean canRetryPayment,
            String latestFailureMessage,
            OrderInstallmentSnapshotDto installmentPlan
    ) {
    }

    public record ProductSellerOfferDto(
            UUID id,
            String offerSku,
            String baseSku,
            String sellerCode,
            String sellerName,
            BigDecimal sellerRating,
            int sellerReviewCount,
            BigDecimal price,
            int availableQty,
            boolean inStock,
            int warrantyMonths,
            boolean fulfilledByZyntro
    ) {
    }

    public record ProductSellerOffersResponseDto(
            UUID productId,
            String productSlug,
            String baseSku,
            String currency,
            int offerCount,
            BigDecimal lowestOfferPrice,
            List<ProductSellerOfferDto> offers
    ) {
    }

    public record RetryPaymentRequest(
            @Size(max = 16) String clientPlatform
    ) {
    }

    public record SandboxSessionDetailDto(
            String sessionId,
            UUID orderId,
            String orderNumber,
            PaymentMethod paymentMethod,
            String installmentProviderName,
            Integer tenureMonths,
            BigDecimal monthlyAmount,
            BigDecimal amount,
            String currency,
            PaymentTransactionStatus status,
            Instant expiresAt,
            String returnUrl
    ) {
    }

    public record SandboxCompleteRequest(
            @NotBlank @Pattern(regexp = "SUCCESS|FAILED", message = "outcome must be SUCCESS or FAILED") String outcome,
            @Size(max = 250) String failureReason
    ) {
    }

    public record SandboxCompleteResponseDto(
            String sessionId,
            UUID orderId,
            PaymentTransactionStatus transactionStatus,
            OrderStatus orderStatus,
            PaymentStatus paymentStatus,
            String returnUrl
    ) {
    }

    public record WebhookAckDto(
            boolean received,
            String outcome
    ) {
    }
}
