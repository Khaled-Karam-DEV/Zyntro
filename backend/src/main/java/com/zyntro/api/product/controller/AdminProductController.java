package com.zyntro.api.product.controller;

import com.zyntro.api.admin.service.AdminAuditService;
import com.zyntro.api.auth.security.ZyntroPrincipal;
import com.zyntro.api.common.api.ApiResponse;
import com.zyntro.api.common.api.PagedResponse;
import com.zyntro.api.product.domain.ProductStatus;
import com.zyntro.api.product.dto.AdminProductDto;
import com.zyntro.api.product.dto.AdminProductSummaryDto;
import com.zyntro.api.product.dto.ProductRequest;
import com.zyntro.api.product.dto.ProductStatusRequest;
import com.zyntro.api.product.service.ProductService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

@RestController
@RequestMapping("/api/v1/admin/products")
@PreAuthorize("hasAnyRole('CATALOG_MANAGER', 'SUPER_ADMIN')")
@RequiredArgsConstructor
public class AdminProductController {

    private final ProductService productService;
    private final AdminAuditService adminAuditService;

    @GetMapping
    public ApiResponse<PagedResponse<AdminProductSummaryDto>> listProducts(
            @RequestParam(required = false) ProductStatus status,
            @RequestParam(required = false) String categoryId,
            @RequestParam(required = false) String brandId,
            @RequestParam(required = false) String query,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ApiResponse.ok(productService.listAdminProducts(status, categoryId, brandId, query, page, size));
    }

    @GetMapping("/{id}")
    public ApiResponse<AdminProductDto> getProduct(@PathVariable String id) {
        return ApiResponse.ok(productService.getAdminProduct(id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<AdminProductDto> createProduct(
            @AuthenticationPrincipal ZyntroPrincipal principal,
            @Valid @RequestBody ProductRequest request
    ) {
        AdminProductDto created = productService.createProduct(request);
        adminAuditService.record(principal, "PRODUCT_CREATE", "PRODUCT", created.id(), null, summarize(created));
        return ApiResponse.ok(created, "Product created.");
    }

    @PutMapping("/{id}")
    public ApiResponse<AdminProductDto> updateProduct(
            @AuthenticationPrincipal ZyntroPrincipal principal,
            @PathVariable String id,
            @Valid @RequestBody ProductRequest request
    ) {
        AdminProductDto before = productService.getAdminProduct(id);
        AdminProductDto updated = productService.updateProduct(id, request);
        boolean priceChanged = !Objects.equals(before.minPrice(), updated.minPrice())
                || !Objects.equals(before.maxPrice(), updated.maxPrice());
        String action = priceChanged ? "PRICE_UPDATE" : "PRODUCT_UPDATE";
        adminAuditService.record(principal, action, "PRODUCT", id, summarize(before), summarize(updated));
        return ApiResponse.ok(updated, "Product updated.");
    }

    @PatchMapping("/{id}/status")
    public ApiResponse<AdminProductDto> updateProductStatus(
            @AuthenticationPrincipal ZyntroPrincipal principal,
            @PathVariable String id,
            @Valid @RequestBody ProductStatusRequest request
    ) {
        AdminProductDto updated = productService.updateProductStatus(id, request);
        adminAuditService.record(principal, "PRODUCT_STATUS_CHANGE", "PRODUCT", id, null, summarize(updated));
        return ApiResponse.ok(updated, "Product status updated.");
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> deleteProduct(
            @AuthenticationPrincipal ZyntroPrincipal principal,
            @PathVariable String id
    ) {
        productService.deleteProduct(id);
        adminAuditService.record(principal, "PRODUCT_DELETE", "PRODUCT", id, null, null);
        return ApiResponse.ok(null, "Product deleted.");
    }

    private static Map<String, Object> summarize(AdminProductDto p) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", p.id());
        map.put("slug", p.slug());
        map.put("nameEn", p.nameEn());
        map.put("status", p.status() != null ? p.status().name() : null);
        map.put("minPrice", p.minPrice());
        map.put("maxPrice", p.maxPrice());
        map.put("version", p.version());
        return map;
    }
}
