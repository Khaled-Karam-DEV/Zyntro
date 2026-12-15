package com.zyntro.api.product.controller;

import com.zyntro.api.common.api.ApiResponse;
import com.zyntro.api.common.api.PagedResponse;
import com.zyntro.api.product.dto.ProductCardDto;
import com.zyntro.api.product.dto.ProductDetailDto;
import com.zyntro.api.product.service.ProductService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/products")
@RequiredArgsConstructor
public class ProductController {

    private final ProductService productService;

    @GetMapping
    public ApiResponse<PagedResponse<ProductCardDto>> listProducts(
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String brand,
            @RequestParam(required = false) Boolean featured,
            @RequestParam(required = false) Boolean discounted,
            @RequestParam(defaultValue = "featured") String sort,
            @RequestParam(defaultValue = "en") String locale,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size
    ) {
        return ApiResponse.ok(productService.listPublishedProducts(
                category, brand, featured, discounted, sort, locale, page, size
        ));
    }

    @GetMapping("/{slug}")
    public ApiResponse<ProductDetailDto> getProductDetail(
            @PathVariable String slug,
            @RequestParam(defaultValue = "en") String locale
    ) {
        return ApiResponse.ok(productService.getPublishedProductBySlug(slug, locale));
    }
}
