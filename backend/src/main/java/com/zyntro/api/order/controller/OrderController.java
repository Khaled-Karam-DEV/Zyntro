package com.zyntro.api.order.controller;

import com.zyntro.api.auth.security.ZyntroPrincipal;
import com.zyntro.api.common.api.ApiResponse;
import com.zyntro.api.common.api.PagedResponse;
import com.zyntro.api.order.dto.OrderDtos.CancelOrderRequest;
import com.zyntro.api.order.dto.OrderDtos.CheckoutRequest;
import com.zyntro.api.order.dto.OrderDtos.CheckoutResult;
import com.zyntro.api.order.dto.OrderDtos.OrderDetailDto;
import com.zyntro.api.order.dto.OrderDtos.OrderSummaryDto;
import com.zyntro.api.order.service.OrderCheckoutService;
import com.zyntro.api.order.service.OrderService;
import com.zyntro.api.payment.dto.PaymentDtos.OrderPaymentStatusDto;
import com.zyntro.api.payment.dto.PaymentDtos.RetryPaymentRequest;
import com.zyntro.api.payment.service.PaymentSessionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/orders")
@RequiredArgsConstructor
public class OrderController {

    private final OrderCheckoutService checkoutService;
    private final OrderService orderService;
    private final PaymentSessionService paymentSessionService;

    @PostMapping("/checkout")
    public ResponseEntity<ApiResponse<OrderDetailDto>> checkout(
            @AuthenticationPrincipal ZyntroPrincipal principal,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @RequestParam(defaultValue = "en") String locale,
            @Valid @RequestBody CheckoutRequest request
    ) {
        try {
            CheckoutResult result = checkoutService.checkout(principal.userId(), idempotencyKey, request, locale);
            HttpStatus status = result.replayed() ? HttpStatus.OK : HttpStatus.CREATED;
            String message = result.replayed()
                    ? "Order already placed for this request."
                    : "Order placed successfully.";
            return ResponseEntity.status(status).body(ApiResponse.ok(result.order(), message));
        } catch (DataIntegrityViolationException ex) {
            return checkoutService.findReplayOrder(principal.userId(), idempotencyKey, locale)
                    .map(replayed -> ResponseEntity.ok(ApiResponse.ok(replayed, "Order already placed for this request.")))
                    .orElseThrow(() -> ex);
        }
    }

    @GetMapping
    public ApiResponse<PagedResponse<OrderSummaryDto>> listMine(
            @AuthenticationPrincipal ZyntroPrincipal principal,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "en") String locale
    ) {
        return ApiResponse.ok(orderService.listMyOrders(principal.userId(), page, size, locale));
    }

    @GetMapping("/{id}")
    public ApiResponse<OrderDetailDto> getMine(
            @AuthenticationPrincipal ZyntroPrincipal principal,
            @PathVariable UUID id,
            @RequestParam(defaultValue = "en") String locale
    ) {
        return ApiResponse.ok(orderService.getMyOrder(principal.userId(), id, locale));
    }

    @PostMapping("/{id}/cancel")
    public ApiResponse<OrderDetailDto> cancelMine(
            @AuthenticationPrincipal ZyntroPrincipal principal,
            @PathVariable UUID id,
            @Valid @RequestBody(required = false) CancelOrderRequest body,
            @RequestParam(defaultValue = "en") String locale
    ) {
        String reason = body != null ? body.reason() : null;
        return ApiResponse.ok(orderService.cancelMyOrder(principal.userId(), id, reason, locale));
    }

    @PostMapping("/{id}/pay")
    public ApiResponse<OrderDetailDto> retryPayment(
            @AuthenticationPrincipal ZyntroPrincipal principal,
            @PathVariable UUID id,
            @Valid @RequestBody(required = false) RetryPaymentRequest body,
            @RequestParam(defaultValue = "en") String locale
    ) {
        String platform = body != null ? body.clientPlatform() : "WEB";
        paymentSessionService.retryPaymentForOrder(principal.userId(), id, platform);
        return ApiResponse.ok(orderService.getMyOrder(principal.userId(), id, locale));
    }

    @GetMapping("/{id}/payment-status")
    public ApiResponse<OrderPaymentStatusDto> getPaymentStatus(
            @AuthenticationPrincipal ZyntroPrincipal principal,
            @PathVariable UUID id,
            @RequestParam(defaultValue = "en") String locale
    ) {
        return ApiResponse.ok(paymentSessionService.getOrderPaymentStatus(principal.userId(), id));
    }
}
