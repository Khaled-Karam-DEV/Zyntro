package com.zyntro.api.order.controller;

import com.zyntro.api.auth.security.ZyntroPrincipal;
import com.zyntro.api.common.api.ApiResponse;
import com.zyntro.api.common.api.PagedResponse;
import com.zyntro.api.order.domain.OrderStatus;
import com.zyntro.api.order.dto.OrderDtos.AdminUpdateOrderStatusRequest;
import com.zyntro.api.order.dto.OrderDtos.OrderDetailDto;
import com.zyntro.api.order.dto.OrderDtos.OrderSummaryDto;
import com.zyntro.api.order.service.OrderService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/orders")
@PreAuthorize("hasAnyRole('SUPER_ADMIN','SUPPORT')")
@RequiredArgsConstructor
public class AdminOrderController {

    private final OrderService orderService;

    @GetMapping
    public ApiResponse<PagedResponse<OrderSummaryDto>> list(
            @RequestParam(required = false) OrderStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "en") String locale
    ) {
        return ApiResponse.ok(orderService.listAdminOrders(status, page, size, locale));
    }

    @PatchMapping("/{id}/status")
    public ApiResponse<OrderDetailDto> updateStatus(
            @AuthenticationPrincipal ZyntroPrincipal principal,
            @PathVariable UUID id,
            @Valid @RequestBody AdminUpdateOrderStatusRequest request,
            @RequestParam(defaultValue = "en") String locale
    ) {
        return ApiResponse.ok(orderService.updateOrderStatusAdmin(
                id,
                request.status(),
                request.note(),
                principal.userId(),
                principal.role().name(),
                locale
        ));
    }
}
