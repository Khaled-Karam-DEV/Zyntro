package com.zyntro.api.order.dto;

import com.zyntro.api.delivery.domain.FulfillmentType;
import com.zyntro.api.order.domain.Order;
import com.zyntro.api.order.domain.OrderItem;
import com.zyntro.api.order.domain.OrderStatus;
import com.zyntro.api.order.domain.OrderStatusHistory;
import com.zyntro.api.order.domain.PaymentMethod;
import com.zyntro.api.order.domain.PaymentStatus;
import com.zyntro.api.payment.dto.PaymentDtos.ActivePaymentSessionDto;
import com.zyntro.api.payment.dto.PaymentDtos.OrderInstallmentSnapshotDto;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class OrderDtos {

    private OrderDtos() {
    }

    public record CheckoutRequest(
            @NotNull FulfillmentType fulfillmentType,
            UUID addressId,
            UUID pickupBranchId,
            @NotNull PaymentMethod paymentMethod,
            @Size(max = 64) String installmentPlanCode,
            @Size(max = 50) String couponCode,
            @NotNull @DecimalMin("0.00") BigDecimal expectedGrandTotal,
            @Size(max = 500) String notes,
            @Size(max = 16) String clientPlatform
    ) {
        public CheckoutRequest(
                FulfillmentType fulfillmentType,
                UUID addressId,
                UUID pickupBranchId,
                PaymentMethod paymentMethod,
                String couponCode,
                BigDecimal expectedGrandTotal,
                String notes
        ) {
            this(fulfillmentType, addressId, pickupBranchId, paymentMethod, null, couponCode, expectedGrandTotal, notes, "WEB");
        }
    }

    public record CancelOrderRequest(
            @Size(max = 300) String reason
    ) {
    }

    public record AdminUpdateOrderStatusRequest(
            @NotNull OrderStatus status,
            @Size(max = 300) String note
    ) {
    }

    public record OrderItemDto(
            UUID id,
            UUID productId,
            String productSlug,
            String sku,
            String title,
            String variantLabel,
            String imageUrl,
            BigDecimal unitPrice,
            int quantity,
            BigDecimal lineTotal,
            boolean heavyAppliance,
            String sellerName,
            boolean fulfilledByZyntro
    ) {
        public static OrderItemDto from(OrderItem item, boolean arabic) {
            String title = arabic && item.getTitleAr() != null && !item.getTitleAr().isBlank()
                    ? item.getTitleAr()
                    : item.getTitleEn();
            String variant = arabic && item.getVariantLabelAr() != null && !item.getVariantLabelAr().isBlank()
                    ? item.getVariantLabelAr()
                    : item.getVariantLabelEn();
            String sellerName = null;
            if (item.getSellerCode() != null && !item.getSellerCode().isBlank()) {
                sellerName = arabic && item.getSellerNameAr() != null && !item.getSellerNameAr().isBlank()
                        ? item.getSellerNameAr()
                        : item.getSellerNameEn();
            }
            return new OrderItemDto(
                    item.getId(),
                    item.getProductId(),
                    item.getProductSlug(),
                    item.getSku(),
                    title,
                    variant,
                    item.getImageUrl(),
                    item.getUnitPrice(),
                    item.getQuantity(),
                    item.getLineTotal(),
                    item.isHeavyAppliance(),
                    sellerName,
                    item.isFulfilledByZyntro()
            );
        }
    }

    public record OrderStatusHistoryDto(
            OrderStatus fromStatus,
            OrderStatus toStatus,
            String note,
            String changedByRole,
            Instant createdAt
    ) {
        public static OrderStatusHistoryDto from(OrderStatusHistory h) {
            return new OrderStatusHistoryDto(
                    h.getFromStatus(),
                    h.getToStatus(),
                    h.getNote(),
                    h.getChangedByRole(),
                    h.getCreatedAt()
            );
        }
    }

    public record OrderSummaryDto(
            UUID id,
            String orderNumber,
            OrderStatus status,
            FulfillmentType fulfillmentType,
            PaymentMethod paymentMethod,
            PaymentStatus paymentStatus,
            BigDecimal grandTotal,
            String currency,
            int itemCount,
            String firstItemTitle,
            String firstItemImage,
            Instant placedAt
    ) {
    }

    public record OrderDetailDto(
            UUID id,
            String orderNumber,
            UUID userId,
            OrderStatus status,
            FulfillmentType fulfillmentType,
            PaymentMethod paymentMethod,
            PaymentStatus paymentStatus,
            BigDecimal subtotal,
            BigDecimal discountTotal,
            BigDecimal shippingFee,
            BigDecimal grandTotal,
            String currency,
            String couponCode,
            boolean hasHeavyAppliance,
            String estimatedDeliveryText,
            String recipientName,
            String recipientPhone,
            String shippingGovernorateCode,
            String shippingGovernorate,
            UUID shippingZoneId,
            String shippingCity,
            String shippingArea,
            String shippingStreetAddress,
            String shippingBuildingApt,
            UUID pickupBranchId,
            String pickupBranchCode,
            String pickupBranchName,
            String pickupBranchAddress,
            String notes,
            String cancellationReason,
            Instant placedAt,
            Instant deliveredAt,
            Instant cancelledAt,
            boolean cancellable,
            Instant reservationExpiresAt,
            Instant paidAt,
            String paymentProvider,
            OrderInstallmentSnapshotDto installmentPlan,
            ActivePaymentSessionDto activePaymentSession,
            List<OrderItemDto> items,
            List<OrderStatusHistoryDto> history
    ) {
        public static OrderDetailDto from(
                Order o,
                List<OrderItem> items,
                List<OrderStatusHistory> history,
                boolean arabic
        ) {
            return from(o, items, history, null, arabic);
        }

        public static OrderDetailDto from(
                Order o,
                List<OrderItem> items,
                List<OrderStatusHistory> history,
                ActivePaymentSessionDto activePaymentSession,
                boolean arabic
        ) {
            boolean cancellable = o.getStatus() == OrderStatus.AWAITING_PAYMENT
                    || o.getStatus() == OrderStatus.PENDING_CONFIRMATION
                    || o.getStatus() == OrderStatus.CONFIRMED;
            return new OrderDetailDto(
                    o.getId(),
                    o.getOrderNumber(),
                    o.getUserId(),
                    o.getStatus(),
                    o.getFulfillmentType(),
                    o.getPaymentMethod(),
                    o.getPaymentStatus(),
                    o.getSubtotal(),
                    o.getDiscountTotal(),
                    o.getShippingFee(),
                    o.getGrandTotal(),
                    o.getCurrency(),
                    o.getCouponCode(),
                    o.isHasHeavyAppliance(),
                    o.getEstimatedDeliveryText(),
                    o.getRecipientName(),
                    o.getRecipientPhone(),
                    o.getShippingGovernorateCode(),
                    o.getShippingGovernorate(),
                    o.getShippingZoneId(),
                    o.getShippingCity(),
                    o.getShippingArea(),
                    o.getShippingStreetAddress(),
                    o.getShippingBuildingApt(),
                    o.getPickupBranchId(),
                    o.getPickupBranchCode(),
                    o.getPickupBranchName(),
                    o.getPickupBranchAddress(),
                    o.getNotes(),
                    o.getCancellationReason(),
                    o.getPlacedAt(),
                    o.getDeliveredAt(),
                    o.getCancelledAt(),
                    cancellable,
                    o.getReservationExpiresAt(),
                    o.getPaidAt(),
                    o.getPaymentProvider(),
                    OrderInstallmentSnapshotDto.fromOrder(o),
                    activePaymentSession,
                    items.stream().map(i -> OrderItemDto.from(i, arabic)).toList(),
                    history.stream().map(OrderStatusHistoryDto::from).toList()
            );
        }
    }

    public record CheckoutResult(OrderDetailDto order, boolean replayed) {
    }
}
