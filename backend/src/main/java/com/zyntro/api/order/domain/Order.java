package com.zyntro.api.order.domain;

import com.zyntro.api.delivery.domain.FulfillmentType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "orders")
@Getter
@Setter
@NoArgsConstructor
public class Order {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "order_number", nullable = false, unique = true, length = 32)
    private String orderNumber;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "idempotency_key", nullable = false, length = 100)
    private String idempotencyKey;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private OrderStatus status;

    @Enumerated(EnumType.STRING)
    @Column(name = "fulfillment_type", nullable = false, length = 24)
    private FulfillmentType fulfillmentType;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_method", nullable = false, length = 24)
    private PaymentMethod paymentMethod;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_status", nullable = false, length = 24)
    private PaymentStatus paymentStatus;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal subtotal;

    @Column(name = "discount_total", nullable = false, precision = 12, scale = 2)
    private BigDecimal discountTotal = BigDecimal.ZERO;

    @Column(name = "shipping_fee", nullable = false, precision = 12, scale = 2)
    private BigDecimal shippingFee = BigDecimal.ZERO;

    @Column(name = "grand_total", nullable = false, precision = 12, scale = 2)
    private BigDecimal grandTotal;

    @Column(nullable = false, length = 8)
    private String currency = "EGP";

    @Column(name = "coupon_id")
    private UUID couponId;

    @Column(name = "coupon_code", length = 50)
    private String couponCode;

    @Column(name = "has_heavy_appliance", nullable = false)
    private boolean hasHeavyAppliance = false;

    @Column(name = "estimated_delivery_text", length = 160)
    private String estimatedDeliveryText;

    @Column(name = "recipient_name", length = 150)
    private String recipientName;

    @Column(name = "recipient_phone", length = 32)
    private String recipientPhone;

    @Column(name = "shipping_governorate_code", length = 32)
    private String shippingGovernorateCode;

    @Column(name = "shipping_governorate", length = 100)
    private String shippingGovernorate;

    @Column(name = "shipping_zone_id")
    private UUID shippingZoneId;

    @Column(name = "shipping_city", length = 100)
    private String shippingCity;

    @Column(name = "shipping_area", length = 100)
    private String shippingArea;

    @Column(name = "shipping_street_address", length = 500)
    private String shippingStreetAddress;

    @Column(name = "shipping_building_apt", length = 150)
    private String shippingBuildingApt;

    @Column(name = "pickup_branch_id")
    private UUID pickupBranchId;

    @Column(name = "pickup_branch_code", length = 64)
    private String pickupBranchCode;

    @Column(name = "pickup_branch_name", length = 200)
    private String pickupBranchName;

    @Column(name = "pickup_branch_address", length = 500)
    private String pickupBranchAddress;

    @Column(length = 500)
    private String notes;

    @Column(name = "cancellation_reason", length = 300)
    private String cancellationReason;

    @Column(name = "placed_at", nullable = false)
    private Instant placedAt;

    @Column(name = "delivered_at")
    private Instant deliveredAt;

    @Column(name = "cancelled_at")
    private Instant cancelledAt;

    @Column(name = "reservation_expires_at")
    private Instant reservationExpiresAt;

    @Column(name = "paid_at")
    private Instant paidAt;

    @Column(name = "payment_provider", length = 32)
    private String paymentProvider;

    @Column(name = "installment_plan_code", length = 64)
    private String installmentPlanCode;

    @Column(name = "installment_provider_code", length = 32)
    private String installmentProviderCode;

    @Column(name = "installment_provider_name", length = 120)
    private String installmentProviderName;

    @Column(name = "installment_provider_type", length = 16)
    private String installmentProviderType;

    @Column(name = "installment_tenure_months")
    private Integer installmentTenureMonths;

    @Column(name = "installment_annual_rate", precision = 6, scale = 3)
    private BigDecimal installmentAnnualRate;

    @Column(name = "installment_down_payment", precision = 12, scale = 2)
    private BigDecimal installmentDownPayment;

    @Column(name = "installment_admin_fee", precision = 12, scale = 2)
    private BigDecimal installmentAdminFee;

    @Column(name = "installment_interest_total", precision = 12, scale = 2)
    private BigDecimal installmentInterestTotal;

    @Column(name = "installment_monthly_amount", precision = 12, scale = 2)
    private BigDecimal installmentMonthlyAmount;

    @Column(name = "installment_total_payable", precision = 12, scale = 2)
    private BigDecimal installmentTotalPayable;

    @Version
    @Column(nullable = false)
    private long version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        if (this.placedAt == null) {
            this.placedAt = now;
        }
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        this.updatedAt = Instant.now();
    }
}
