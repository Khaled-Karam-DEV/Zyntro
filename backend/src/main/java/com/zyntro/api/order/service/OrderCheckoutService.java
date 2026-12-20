package com.zyntro.api.order.service;

import com.zyntro.api.cart.service.CartService;
import com.zyntro.api.cart.service.CartService.HydratedCart;
import com.zyntro.api.cart.service.CartService.HydratedCartLine;
import com.zyntro.api.common.exception.AppException;
import com.zyntro.api.coupon.dto.CouponDtos.CouponEvaluation;
import com.zyntro.api.coupon.service.CouponService;
import com.zyntro.api.delivery.domain.FulfillmentType;
import com.zyntro.api.delivery.service.DeliveryEstimatorService.CartDeliveryEstimate;
import com.zyntro.api.inventory.lock.SkuLockService;
import com.zyntro.api.inventory.lock.SkuLockService.LockHandle;
import com.zyntro.api.inventory.repository.SkuInventoryRepository;
import com.zyntro.api.inventory.sync.SkuInventoryChangedEvent;
import com.zyntro.api.order.config.CheckoutProperties;
import com.zyntro.api.order.domain.Order;
import com.zyntro.api.order.domain.OrderItem;
import com.zyntro.api.order.domain.OrderStatus;
import com.zyntro.api.order.domain.OrderStatusHistory;
import com.zyntro.api.order.domain.PaymentMethod;
import com.zyntro.api.order.domain.PaymentStatus;
import com.zyntro.api.order.dto.OrderDtos.CheckoutRequest;
import com.zyntro.api.order.dto.OrderDtos.CheckoutResult;
import com.zyntro.api.order.dto.OrderDtos.OrderDetailDto;
import com.zyntro.api.order.event.OrderEvents.OrderPlacedEvent;
import com.zyntro.api.payment.config.PaymentProperties;
import com.zyntro.api.payment.dto.PaymentDtos.ActivePaymentSessionDto;
import com.zyntro.api.payment.dto.PaymentDtos.OrderInstallmentSnapshotDto;
import com.zyntro.api.payment.event.PaymentEvents.OrderCartClearEvent;
import com.zyntro.api.payment.service.InstallmentCalculatorService;
import com.zyntro.api.payment.service.PaymentSessionService;
import com.zyntro.api.order.repository.OrderItemRepository;
import com.zyntro.api.order.repository.OrderRepository;
import com.zyntro.api.order.repository.OrderStatusHistoryRepository;
import com.zyntro.api.user.domain.Address;
import com.zyntro.api.user.domain.User;
import com.zyntro.api.user.repository.AddressRepository;
import com.zyntro.api.user.repository.UserRepository;
import com.zyntro.api.observability.ZyntroMetrics;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.Year;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class OrderCheckoutService {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final BigDecimal ZERO_MONEY = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    private final CartService cartService;
    private final SkuLockService skuLockService;
    private final SkuInventoryRepository skuInventoryRepository;
    private final CouponService couponService;
    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final OrderStatusHistoryRepository historyRepository;
    private final AddressRepository addressRepository;
    private final UserRepository userRepository;
    private final CheckoutProperties checkoutProperties;
    private final PaymentProperties paymentProperties;
    private final InstallmentCalculatorService installmentCalculatorService;
    private final PaymentSessionService paymentSessionService;
    private final ApplicationEventPublisher eventPublisher;
    private ZyntroMetrics zyntroMetrics;

    @Autowired(required = false)
    void setZyntroMetrics(ZyntroMetrics zyntroMetrics) {
        this.zyntroMetrics = zyntroMetrics;
    }

    @Transactional
    public CheckoutResult checkoutCod(
            UUID userId,
            String rawIdempotencyKey,
            CheckoutRequest request,
            String rawLocale
    ) {
        return checkout(userId, rawIdempotencyKey, request, rawLocale);
    }

    @Transactional
    public CheckoutResult checkout(
            UUID userId,
            String rawIdempotencyKey,
            CheckoutRequest request,
            String rawLocale
    ) {
        String idempotencyKey = requireIdempotencyKey(rawIdempotencyKey);
        boolean arabic = "ar".equalsIgnoreCase(rawLocale);
        boolean isCod = request.paymentMethod() == PaymentMethod.COD;
        boolean isInstallment = request.paymentMethod() == PaymentMethod.INSTALLMENT;

        // 1. Idempotency replay check before locking or mutating stock
        Order existing = orderRepository.findByUserIdAndIdempotencyKey(userId, idempotencyKey).orElse(null);
        if (existing != null) {
            return new CheckoutResult(loadDetail(existing, arabic), true);
        }

        User user = userRepository.findByIdAndDeletedFalse(userId)
                .orElseThrow(() -> new AppException("USER_NOT_FOUND", "Active user account not found.", HttpStatus.UNAUTHORIZED));

        if (isCod && checkoutProperties.cod().requireVerifiedPhone() && !user.isPhoneVerified()) {
            throw new AppException(
                    "PHONE_VERIFICATION_REQUIRED",
                    arabic
                            ? "يرجى تأكيد رقم هاتفك أولاً لإتمام الطلب بالدفع عند الاستلام."
                            : "Please verify your phone number before placing a Cash on Delivery order.",
                    HttpStatus.FORBIDDEN
            );
        }

        Address shippingAddress = null;
        UUID zoneId = null;
        UUID pickupBranchId = null;
        if (request.fulfillmentType() == FulfillmentType.HOME_DELIVERY) {
            if (request.addressId() == null) {
                throw new AppException("ADDRESS_REQUIRED", "Please select a delivery address.", HttpStatus.BAD_REQUEST);
            }
            shippingAddress = addressRepository.findByIdAndUserId(request.addressId(), userId)
                    .orElseThrow(() -> new AppException("ADDRESS_NOT_FOUND", "Selected delivery address was not found.", HttpStatus.NOT_FOUND));
            if (shippingAddress.getZoneId() == null) {
                throw new AppException(
                        "ADDRESS_ZONE_REQUIRED",
                        "Selected address is missing a delivery zone. Please update it first.",
                        HttpStatus.BAD_REQUEST
                );
            }
            zoneId = shippingAddress.getZoneId();
        } else {
            if (request.pickupBranchId() == null) {
                throw new AppException("PICKUP_BRANCH_REQUIRED", "Please select a store pickup branch.", HttpStatus.BAD_REQUEST);
            }
            pickupBranchId = request.pickupBranchId();
        }

        // 2. Hydrate live cart from Redis + PostgreSQL sku_inventory
        HydratedCart initial = cartService.hydrateForCheckout(
                userId,
                rawLocale,
                zoneId,
                pickupBranchId,
                request.fulfillmentType(),
                request.couponCode()
        );
        if (initial.lines().isEmpty()) {
            throw new AppException("CART_EMPTY", "Your cart is empty.", HttpStatus.BAD_REQUEST);
        }

        List<String> sortedSkus = initial.lines().stream()
                .map(l -> l.dto().sku())
                .sorted()
                .toList();

        // 3. Acquire distributed SKU locks in deterministic sorted order to prevent deadlocks
        try (LockHandle ignored = skuLockService.acquireSortedLocks(sortedSkus)) {
            HydratedCart hydrated = cartService.hydrateForCheckout(
                    userId,
                    rawLocale,
                    zoneId,
                    pickupBranchId,
                    request.fulfillmentType(),
                    request.couponCode()
            );
            if (hydrated.lines().isEmpty()) {
                throw new AppException("CART_EMPTY", "Your cart is empty.", HttpStatus.BAD_REQUEST);
            }

            CartDeliveryEstimate delivery = hydrated.deliveryEstimate();
            if (delivery == null || !delivery.deliveryAvailable()) {
                String msg = delivery != null && delivery.unavailableReason() != null
                        ? delivery.unavailableReason()
                        : "Delivery is unavailable for the selected option.";
                throw new AppException("DELIVERY_UNAVAILABLE", msg, HttpStatus.BAD_REQUEST);
            }
            if (isCod
                    && request.fulfillmentType() == FulfillmentType.HOME_DELIVERY
                    && delivery.zone() != null
                    && !delivery.zone().codSupported()) {
                throw new AppException(
                        "COD_NOT_SUPPORTED",
                        arabic ? "الدفع عند الاستلام غير متاح لهذه المنطقة." : "Cash on Delivery is not available for this zone.",
                        HttpStatus.BAD_REQUEST
                );
            }

            CouponEvaluation couponEval = hydrated.couponEvaluation();
            if (couponEval != null && !couponEval.valid()) {
                throw new AppException(couponEval.errorCode(), couponEval.message(), HttpStatus.CONFLICT);
            }

            BigDecimal serverGrandTotal = scaleMoney(hydrated.cartDto().grandTotal());
            BigDecimal expectedTotal = scaleMoney(request.expectedGrandTotal());
            if (serverGrandTotal.compareTo(expectedTotal) != 0) {
                if (zyntroMetrics != null) {
                    zyntroMetrics.recordOrderCheckout(request.paymentMethod().name(), "price_changed");
                }
                throw new AppException(
                        "CART_PRICE_CHANGED",
                        arabic
                                ? "تم تحديث أسعار المنتجات أو رسوم الشحن إلى " + serverGrandTotal.toPlainString() + " ج.م. يرجى المراجعة والتأكيد."
                                : "Cart total updated to " + serverGrandTotal.toPlainString() + " EGP. Please review and confirm.",
                        HttpStatus.CONFLICT
                );
            }

            if (isCod) {
                BigDecimal maxCod = scaleMoney(checkoutProperties.cod().maxOrderTotal());
                if (serverGrandTotal.compareTo(maxCod) > 0) {
                    throw new AppException(
                            "COD_LIMIT_EXCEEDED",
                            arabic
                                    ? "الحد الأقصى للدفع عند الاستلام هو " + maxCod.toPlainString() + " ج.م."
                                    : "Cash on Delivery orders cannot exceed " + maxCod.toPlainString() + " EGP.",
                            HttpStatus.BAD_REQUEST
                    );
                }
            }

            OrderInstallmentSnapshotDto installmentSnapshot = null;
            if (isInstallment) {
                installmentSnapshot = installmentCalculatorService.resolveAndValidatePlanSnapshot(
                        request.installmentPlanCode(),
                        serverGrandTotal,
                        rawLocale
                );
            }

            // 4. Atomic PostgreSQL stock decrement (COD) or reservation (CARD / INSTALLMENT)
            List<HydratedCartLine> sortedLines = hydrated.lines().stream()
                    .sorted(Comparator.comparing(l -> l.dto().sku()))
                    .toList();
            Set<UUID> touchedProductIds = new HashSet<>();
            for (HydratedCartLine line : sortedLines) {
                int changed = isCod
                        ? skuInventoryRepository.decrementAvailableQty(line.dto().sku(), line.dto().quantity())
                        : skuInventoryRepository.reserveQty(line.dto().sku(), line.dto().quantity());
                if (changed == 0) {
                    if (zyntroMetrics != null) {
                        zyntroMetrics.recordOrderCheckout(request.paymentMethod().name(), "out_of_stock");
                    }
                    throw new AppException(
                            "INSUFFICIENT_STOCK",
                            arabic
                                    ? "الكمية المطلوبة غير متوفرة للمنتج: " + line.dto().title()
                                    : "Insufficient stock for item: " + line.dto().title(),
                            HttpStatus.CONFLICT
                    );
                }
                touchedProductIds.add(line.dto().productId());
            }

            // 5. Persist Order + OrderItems + StatusHistory
            Instant now = Instant.now();
            Order order = new Order();
            order.setOrderNumber(generateOrderNumber());
            order.setUserId(userId);
            order.setIdempotencyKey(idempotencyKey);
            order.setStatus(isCod ? OrderStatus.PENDING_CONFIRMATION : OrderStatus.AWAITING_PAYMENT);
            order.setFulfillmentType(request.fulfillmentType());
            order.setPaymentMethod(request.paymentMethod());
            order.setPaymentStatus(PaymentStatus.PENDING);
            order.setSubtotal(scaleMoney(hydrated.cartDto().subtotal()));
            order.setDiscountTotal(scaleMoney(hydrated.cartDto().discountTotal()));
            order.setShippingFee(scaleMoney(hydrated.cartDto().shippingFee()));
            order.setGrandTotal(serverGrandTotal);
            order.setCurrency("EGP");
            order.setHasHeavyAppliance(hydrated.cartDto().hasHeavyAppliance());
            order.setEstimatedDeliveryText(delivery.estimatedWindowText());
            order.setNotes(cleanOptional(request.notes()));
            order.setPlacedAt(now);

            if (!isCod) {
                order.setReservationExpiresAt(now.plusSeconds(paymentProperties.reservationMinutes() * 60L));
            }
            if (installmentSnapshot != null) {
                order.setInstallmentPlanCode(installmentSnapshot.planCode());
                order.setInstallmentProviderCode(installmentSnapshot.providerCode());
                order.setInstallmentProviderName(installmentSnapshot.providerName());
                order.setInstallmentProviderType(installmentSnapshot.providerType());
                order.setInstallmentTenureMonths(installmentSnapshot.tenureMonths());
                order.setInstallmentAnnualRate(installmentSnapshot.annualInterestRate());
                order.setInstallmentDownPayment(installmentSnapshot.downPayment());
                order.setInstallmentAdminFee(installmentSnapshot.adminFee());
                order.setInstallmentInterestTotal(installmentSnapshot.interestTotal());
                order.setInstallmentMonthlyAmount(installmentSnapshot.monthlyAmount());
                order.setInstallmentTotalPayable(installmentSnapshot.totalPayable());
            }

            if (couponEval != null && couponEval.valid()) {
                order.setCouponId(couponEval.couponId());
                order.setCouponCode(couponEval.code());
            }

            if (shippingAddress != null) {
                order.setRecipientName(shippingAddress.getRecipientName());
                order.setRecipientPhone(shippingAddress.getPhone());
                order.setShippingGovernorateCode(shippingAddress.getGovernorateCode());
                order.setShippingGovernorate(shippingAddress.getGovernorate());
                order.setShippingZoneId(shippingAddress.getZoneId());
                order.setShippingCity(shippingAddress.getCity());
                order.setShippingArea(shippingAddress.getArea());
                order.setShippingStreetAddress(shippingAddress.getStreetAddress());
                order.setShippingBuildingApt(shippingAddress.getBuildingFloorApt());
            } else {
                order.setRecipientName(user.getFullName());
                order.setRecipientPhone(user.getPhone());
                order.setPickupBranchId(delivery.pickupBranchId());
                order.setPickupBranchCode(delivery.pickupBranchCode());
                order.setPickupBranchName(delivery.pickupBranchName());
                order.setPickupBranchAddress(delivery.pickupBranchAddress());
            }

            Order savedOrder = orderRepository.saveAndFlush(order);

            List<OrderItem> savedItems = new ArrayList<>(sortedLines.size());
            int totalQty = 0;
            for (HydratedCartLine line : sortedLines) {
                OrderItem item = new OrderItem();
                item.setOrderId(savedOrder.getId());
                item.setProductId(line.dto().productId());
                item.setProductSlug(line.dto().productSlug());
                item.setSku(line.dto().sku());
                item.setTitleEn(line.product().getNameEn());
                item.setTitleAr(line.product().getNameAr());
                item.setVariantLabelEn(line.variant().getLabelEn());
                item.setVariantLabelAr(line.variant().getLabelAr());
                item.setImageUrl(line.dto().imageUrl());
                item.setCategorySlug(line.dto().categorySlug());
                item.setBrandSlug(line.dto().brandSlug());
                item.setUnitPrice(scaleMoney(line.dto().unitPrice()));
                item.setQuantity(line.dto().quantity());
                item.setLineTotal(scaleMoney(line.dto().lineTotal()));
                item.setHeavyAppliance(line.heavyAppliance());
                item.setSellerCode(line.sellerCode());
                item.setSellerNameEn(line.sellerNameEn());
                item.setSellerNameAr(line.sellerNameAr());
                item.setFulfilledByZyntro(line.fulfilledByZyntro());
                savedItems.add(item);
                totalQty += line.dto().quantity();
            }
            orderItemRepository.saveAll(savedItems);

            // 6. Atomically redeem coupon inside the same ACID transaction
            if (couponEval != null && couponEval.valid()) {
                couponService.redeemAtomically(
                        couponEval.couponId(),
                        savedOrder.getId(),
                        userId,
                        couponEval.discountAmount()
                );
            }

            OrderStatusHistory initialHistory = new OrderStatusHistory();
            initialHistory.setOrderId(savedOrder.getId());
            initialHistory.setFromStatus(null);
            initialHistory.setToStatus(savedOrder.getStatus());
            initialHistory.setNote(isCod
                    ? "Order placed via Cash on Delivery."
                    : "Order created; stock reserved for online payment (" + request.paymentMethod() + ").");
            initialHistory.setChangedBy(userId);
            initialHistory.setChangedByRole("CUSTOMER");
            historyRepository.save(initialHistory);

            ActivePaymentSessionDto session = null;
            if (!isCod) {
                session = paymentSessionService.createSessionForOrder(savedOrder, request.clientPlatform());
            }

            // 7. AFTER_COMMIT listeners sync MongoDB/Typesense, clear Redis cart, and (COD only) send email
            eventPublisher.publishEvent(new SkuInventoryChangedEvent(touchedProductIds));
            if (isCod) {
                eventPublisher.publishEvent(new OrderPlacedEvent(
                        savedOrder.getId(),
                        savedOrder.getOrderNumber(),
                        userId,
                        user.getEmail(),
                        user.getFullName(),
                        savedOrder.getGrandTotal(),
                        savedOrder.getCurrency(),
                        totalQty
                ));
            } else {
                eventPublisher.publishEvent(new OrderCartClearEvent(userId, savedOrder.getOrderNumber()));
            }

            if (zyntroMetrics != null) {
                zyntroMetrics.recordOrderCheckout(request.paymentMethod().name(), "success");
            }
            return new CheckoutResult(
                    OrderDetailDto.from(savedOrder, savedItems, List.of(initialHistory), session, arabic),
                    false
            );
        }
    }

    @Transactional(readOnly = true)
    public Optional<OrderDetailDto> findReplayOrder(UUID userId, String rawIdempotencyKey, String rawLocale) {
        if (userId == null || rawIdempotencyKey == null || rawIdempotencyKey.isBlank()) {
            return Optional.empty();
        }
        boolean arabic = "ar".equalsIgnoreCase(rawLocale);
        return orderRepository.findByUserIdAndIdempotencyKey(userId, rawIdempotencyKey.trim())
                .map(existing -> loadDetail(existing, arabic));
    }

    private OrderDetailDto loadDetail(Order order, boolean arabic) {
        List<OrderItem> items = orderItemRepository.findByOrderId(order.getId());
        List<OrderStatusHistory> history = historyRepository.findByOrderIdOrderByCreatedAtAsc(order.getId());
        ActivePaymentSessionDto session = paymentSessionService.findLatestSessionDto(order.getId()).orElse(null);
        return OrderDetailDto.from(order, items, history, session, arabic);
    }

    private static String requireIdempotencyKey(String raw) {
        if (raw == null || raw.isBlank() || raw.trim().length() > 100) {
            throw new AppException(
                    "IDEMPOTENCY_KEY_REQUIRED",
                    "A valid Idempotency-Key header (1-100 chars) is required for checkout.",
                    HttpStatus.BAD_REQUEST
            );
        }
        return raw.trim();
    }

    private String generateOrderNumber() {
        int year = Year.now().getValue();
        for (int attempt = 0; attempt < 5; attempt++) {
            int num = 100000 + RANDOM.nextInt(900000);
            String candidate = "ZYN-" + year + "-" + num;
            if (!orderRepository.existsByOrderNumber(candidate)) {
                return candidate;
            }
        }
        return "ZYN-" + year + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(java.util.Locale.ROOT);
    }

    private static String cleanOptional(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        return trimmed.length() > 500 ? trimmed.substring(0, 500) : trimmed;
    }

    private static BigDecimal scaleMoney(BigDecimal val) {
        return (val == null ? ZERO_MONEY : val).setScale(2, RoundingMode.HALF_UP);
    }
}
