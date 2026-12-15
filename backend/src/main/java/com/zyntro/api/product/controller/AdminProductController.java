package com.zyntro.api.product.controller;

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

@RestController
@RequestMapping("/api/v1/admin/products")
@PreAuthorize("hasAnyRole('CATALOG_MANAGER', 'SUPER_ADMIN')")
@RequiredArgsConstructor
public class AdminProductController {

    private final ProductService productService;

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
    public ApiResponse<AdminProductDto> createProduct(@Valid @RequestBody ProductRequest request) {
        return ApiResponse.ok(productService.createProduct(request), "Product created.");
    }

    @PutMapping("/{id}")
    public ApiResponse<AdminProductDto> updateProduct(
            @PathVariable String id,
            @Valid @RequestBody ProductRequest request
    ) {
        return ApiResponse.ok(productService.updateProduct(id, request), "Product updated.");
    }

    @PatchMapping("/{id}/status")
    public ApiResponse<AdminProductDto> updateProductStatus(
            @PathVariable String id,
            @Valid @RequestBody ProductStatusRequest request
    ) {
        return ApiResponse.ok(productService.updateProductStatus(id, request), "Product status updated.");
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> deleteProduct(@PathVariable String id) {
        productService.deleteProduct(id);
        return ApiResponse.ok(null, "Product deleted.");
    }
}
