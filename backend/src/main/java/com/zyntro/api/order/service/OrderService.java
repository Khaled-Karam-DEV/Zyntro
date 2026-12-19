package com.zyntro.api.order.service;

import com.zyntro.api.catalog.dto.CatalogValidationSupport;
import com.zyntro.api.common.api.PagedResponse;
import com.zyntro.api.common.exception.AppException;
import com.zyntro.api.coupon.service.CouponService;
import com.zyntro.api.inventory.repository.SkuInventoryRepository;
import com.zyntro.api.inventory.sync.SkuInventoryChangedEvent;
import com.zyntro.api.order.domain.Order;
import com.zyntro.api.order.domain.OrderItem;
import com.zyntro.api.order.domain.OrderStatus;
import com.zyntro.api.order.domain.OrderStatusHistory;
import com.zyntro.api.order.domain.PaymentMethod;
import com.zyntro.api.order.domain.PaymentStatus;
import com.zyntro.api.order.dto.OrderDtos.OrderDetailDto;
import com.zyntro.api.order.dto.OrderDtos.OrderSummaryDto;
import com.zyntro.api.order.event.OrderEvents.OrderDeliveredEvent;
import com.zyntro.api.order.repository.OrderItemRepository;
import com.zyntro.api.order.repository.OrderRepository;
import com.zyntro.api.order.repository.OrderStatusHistoryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class OrderService {

    private static final int MAX_PAGE = 500;
    private static final int MAX_SIZE = 30;
    private static final Map<OrderStatus, Set<OrderStatus>> ALLOWED_TRANSITIONS = buildTransitions();

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final OrderStatusHistoryRepository historyRepository;
    private final SkuInventoryRepository skuInventoryRepository;
    private final CouponService couponService;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional(readOnly = true)
    public PagedResponse<OrderSummaryDto> listMyOrders(UUID userId, int rawPage, int rawSize, String rawLocale) {
        String locale = CatalogValidationSupport.normalizeLocale(rawLocale);
        boolean arabic = "ar".equals(locale);
        Pageable pageable = PageRequest.of(clampPage(rawPage), clampSize(rawSize));
        Page<Order> page = orderRepository.findByUserIdOrderByPlacedAtDesc(userId, pageable);
        return toSummaryPage(page, arabic);
    }

    @Transactional(readOnly = true)
    public OrderDetailDto getMyOrder(UUID userId, UUID orderId, String rawLocale) {
        boolean arabic = "ar".equals(CatalogValidationSupport.normalizeLocale(rawLocale));
        Order order = orderRepository.findByIdAndUserId(orderId, userId)
                .orElseThrow(() -> new AppException("ORDER_NOT_FOUND", "Order not found.", HttpStatus.NOT_FOUND));
        return toDetail(order, arabic);
    }

    @Transactional
    public OrderDetailDto cancelMyOrder(UUID userId, UUID orderId, String reason, String rawLocale) {
        boolean arabic = "ar".equals(CatalogValidationSupport.normalizeLocale(rawLocale));
        Order order = orderRepository.findByIdAndUserId(orderId, userId)
                .orElseThrow(() -> new AppException("ORDER_NOT_FOUND", "Order not found.", HttpStatus.NOT_FOUND));
        if (order.getStatus() != OrderStatus.PENDING_CONFIRMATION && order.getStatus() != OrderStatus.CONFIRMED) {
            throw new AppException(
                    "ORDER_CANNOT_BE_CANCELLED",
                    arabic
                            ? "لا يمكن إلغاء الطلب بعد بدء تجهيزه أو شحنه."
                            : "This order can no longer be cancelled once processing or shipping has started.",
                    HttpStatus.CONFLICT
            );
        }
        return performCancellation(order, reason, userId, "CUSTOMER", arabic);
    }

    @Transactional(readOnly = true)
    public PagedResponse<OrderSummaryDto> listAdminOrders(OrderStatus status, int rawPage, int rawSize, String rawLocale) {
        boolean arabic = "ar".equals(CatalogValidationSupport.normalizeLocale(rawLocale));
        Pageable pageable = PageRequest.of(clampPage(rawPage), clampSize(rawSize));
        Page<Order> page = status == null
                ? orderRepository.findAllByOrderByPlacedAtDesc(pageable)
                : orderRepository.findByStatusOrderByPlacedAtDesc(status, pageable);
        return toSummaryPage(page, arabic);
    }

    @Transactional
    public OrderDetailDto updateOrderStatusAdmin(
            UUID orderId,
            OrderStatus nextStatus,
            String note,
            UUID adminUserId,
            String adminRole,
            String rawLocale
    ) {
        boolean arabic = "ar".equals(CatalogValidationSupport.normalizeLocale(rawLocale));
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new AppException("ORDER_NOT_FOUND", "Order not found.", HttpStatus.NOT_FOUND));

        OrderStatus current = order.getStatus();
        if (current == nextStatus) {
            return toDetail(order, arabic);
        }
        Set<OrderStatus> allowed = ALLOWED_TRANSITIONS.getOrDefault(current, Set.of());
        if (!allowed.contains(nextStatus)) {
            throw new AppException(
                    "INVALID_ORDER_TRANSITION",
                    "Cannot transition order from " + current + " to " + nextStatus + ".",
                    HttpStatus.CONFLICT
            );
        }

        if (nextStatus == OrderStatus.CANCELLED) {
            return performCancellation(order, note, adminUserId, adminRole, arabic);
        }

        order.setStatus(nextStatus);
        if (nextStatus == OrderStatus.DELIVERED) {
            order.setDeliveredAt(Instant.now());
            if (order.getPaymentMethod() == PaymentMethod.COD) {
                order.setPaymentStatus(PaymentStatus.PAID);
            }
        }
        Order saved = orderRepository.save(order);

        OrderStatusHistory history = recordHistory(saved.getId(), current, nextStatus, note, adminUserId, adminRole);

        List<OrderItem> items = orderItemRepository.findByOrderId(saved.getId());
        if (nextStatus == OrderStatus.DELIVERED) {
            Set<UUID> productIds = new HashSet<>();
            items.forEach(i -> productIds.add(i.getProductId()));
            eventPublisher.publishEvent(new OrderDeliveredEvent(saved.getId(), saved.getUserId(), productIds));
        }

        List<OrderStatusHistory> fullHistory = historyRepository.findByOrderIdOrderByCreatedAtAsc(saved.getId());
        if (fullHistory.isEmpty()) {
            fullHistory = List.of(history);
        }
        return OrderDetailDto.from(saved, items, fullHistory, arabic);
    }

    private OrderDetailDto performCancellation(
            Order order,
            String reason,
            UUID actorId,
            String actorRole,
            boolean arabic
    ) {
        OrderStatus previous = order.getStatus();
        String safeReason = (reason == null || reason.isBlank()) ? "Cancelled by " + actorRole.toLowerCase() : reason.trim();
        if (safeReason.length() > 300) {
            safeReason = safeReason.substring(0, 300);
        }

        order.setStatus(OrderStatus.CANCELLED);
        order.setCancellationReason(safeReason);
        order.setCancelledAt(Instant.now());
        Order saved = orderRepository.save(order);

        List<OrderItem> items = orderItemRepository.findByOrderId(saved.getId());
        Set<UUID> touchedProductIds = new HashSet<>();
        for (OrderItem item : items) {
            skuInventoryRepository.incrementAvailableQty(item.getSku(), item.getQuantity());
            touchedProductIds.add(item.getProductId());
        }
        couponService.releaseRedemptionsForOrder(saved.getId());

        recordHistory(saved.getId(), previous, OrderStatus.CANCELLED, safeReason, actorId, actorRole);
        eventPublisher.publishEvent(new SkuInventoryChangedEvent(touchedProductIds));
        return toDetail(saved, arabic);
    }

    private OrderStatusHistory recordHistory(
            UUID orderId,
            OrderStatus from,
            OrderStatus to,
            String note,
            UUID actorId,
            String actorRole
    ) {
        OrderStatusHistory h = new OrderStatusHistory();
        h.setOrderId(orderId);
        h.setFromStatus(from);
        h.setToStatus(to);
        h.setNote(note != null && note.length() > 300 ? note.substring(0, 300) : note);
        h.setChangedBy(actorId);
        h.setChangedByRole(actorRole);
        return historyRepository.save(h);
    }

    private PagedResponse<OrderSummaryDto> toSummaryPage(Page<Order> page, boolean arabic) {
        List<UUID> orderIds = page.getContent().stream().map(Order::getId).toList();
        Map<UUID, List<OrderItem>> itemsByOrder = new HashMap<>();
        if (!orderIds.isEmpty()) {
            for (OrderItem item : orderItemRepository.findByOrderIdIn(orderIds)) {
                itemsByOrder.computeIfAbsent(item.getOrderId(), k -> new java.util.ArrayList<>()).add(item);
            }
        }
        return PagedResponse.from(page, o -> {
            List<OrderItem> items = itemsByOrder.getOrDefault(o.getId(), List.of());
            OrderItem first = items.isEmpty() ? null : items.get(0);
            String title = first == null ? "" : (arabic && first.getTitleAr() != null ? first.getTitleAr() : first.getTitleEn());
            return new OrderSummaryDto(
                    o.getId(),
                    o.getOrderNumber(),
                    o.getStatus(),
                    o.getFulfillmentType(),
                    o.getPaymentMethod(),
                    o.getPaymentStatus(),
                    o.getGrandTotal(),
                    o.getCurrency(),
                    items.size(),
                    title,
                    first != null ? first.getImageUrl() : null,
                    o.getPlacedAt()
            );
        });
    }

    private OrderDetailDto toDetail(Order order, boolean arabic) {
        List<OrderItem> items = orderItemRepository.findByOrderId(order.getId());
        List<OrderStatusHistory> history = historyRepository.findByOrderIdOrderByCreatedAtAsc(order.getId());
        return OrderDetailDto.from(order, items, history, arabic);
    }

    private static int clampPage(int page) {
        return Math.max(0, Math.min(page, MAX_PAGE));
    }

    private static int clampSize(int size) {
        return size <= 0 ? 10 : Math.min(size, MAX_SIZE);
    }

    private static Map<OrderStatus, Set<OrderStatus>> buildTransitions() {
        Map<OrderStatus, Set<OrderStatus>> map = new EnumMap<>(OrderStatus.class);
        map.put(OrderStatus.PENDING_CONFIRMATION, EnumSet.of(OrderStatus.CONFIRMED, OrderStatus.CANCELLED));
        map.put(OrderStatus.CONFIRMED, EnumSet.of(OrderStatus.PROCESSING, OrderStatus.CANCELLED));
        map.put(OrderStatus.PROCESSING, EnumSet.of(OrderStatus.SHIPPED, OrderStatus.DELIVERED, OrderStatus.CANCELLED));
        map.put(OrderStatus.SHIPPED, EnumSet.of(OrderStatus.DELIVERED, OrderStatus.CANCELLED));
        map.put(OrderStatus.DELIVERED, Set.of());
        map.put(OrderStatus.CANCELLED, Set.of());
        return map;
    }
}
