package com.zyntro.api.admin.controller;

import com.zyntro.api.admin.dto.AdminDtos.AdminInventoryAdjustRequest;
import com.zyntro.api.admin.dto.AdminDtos.AdminInventorySkuDto;
import com.zyntro.api.admin.service.AdminInventoryService;
import com.zyntro.api.auth.security.ZyntroPrincipal;
import com.zyntro.api.common.api.ApiResponse;
import com.zyntro.api.common.api.PagedResponse;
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

@RestController
@RequestMapping("/api/v1/admin/inventory")
@PreAuthorize("hasAnyRole('SUPER_ADMIN','CATALOG_MANAGER')")
@RequiredArgsConstructor
public class AdminInventoryController {

    private final AdminInventoryService inventoryService;

    @GetMapping("/low-stock")
    public ApiResponse<PagedResponse<AdminInventorySkuDto>> listLowStock(
            @RequestParam(defaultValue = "5") int threshold,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ApiResponse.ok(inventoryService.listLowStock(threshold, page, size));
    }

    @PatchMapping("/{sku}")
    public ApiResponse<AdminInventorySkuDto> adjustStock(
            @AuthenticationPrincipal ZyntroPrincipal principal,
            @PathVariable String sku,
            @Valid @RequestBody AdminInventoryAdjustRequest request
    ) {
        return ApiResponse.ok(inventoryService.adjustStock(sku, request, principal), "Stock adjusted.");
    }
}
