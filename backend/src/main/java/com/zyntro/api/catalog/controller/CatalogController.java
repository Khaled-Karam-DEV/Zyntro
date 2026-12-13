package com.zyntro.api.catalog.controller;

import com.zyntro.api.catalog.dto.BrandDto;
import com.zyntro.api.catalog.dto.CategoryDetailDto;
import com.zyntro.api.catalog.dto.CategoryTreeNodeDto;
import com.zyntro.api.catalog.dto.SpecTemplateDto;
import com.zyntro.api.catalog.service.CatalogBrandService;
import com.zyntro.api.catalog.service.CatalogCategoryService;
import com.zyntro.api.catalog.service.SpecTemplateService;
import com.zyntro.api.common.api.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/catalog")
@RequiredArgsConstructor
public class CatalogController {

    private final CatalogCategoryService categoryService;
    private final CatalogBrandService brandService;
    private final SpecTemplateService specTemplateService;

    @GetMapping("/categories/tree")
    public ApiResponse<List<CategoryTreeNodeDto>> getCategoryTree(
            @RequestParam(defaultValue = "en") String locale
    ) {
        return ApiResponse.ok(categoryService.getCategoryTree(locale));
    }

    @GetMapping("/categories/{slug}")
    public ApiResponse<CategoryDetailDto> getCategoryDetail(
            @PathVariable String slug,
            @RequestParam(defaultValue = "en") String locale
    ) {
        return ApiResponse.ok(categoryService.getCategoryDetail(slug, locale));
    }

    @GetMapping("/brands")
    public ApiResponse<List<BrandDto>> getBrands(
            @RequestParam(required = false) String category,
            @RequestParam(defaultValue = "en") String locale
    ) {
        return ApiResponse.ok(brandService.getActiveBrands(category, locale));
    }

    @GetMapping("/spec-templates")
    public ApiResponse<List<SpecTemplateDto>> getSpecTemplates(
            @RequestParam(defaultValue = "en") String locale
    ) {
        return ApiResponse.ok(specTemplateService.getActiveTemplates(locale));
    }

    @GetMapping("/spec-templates/{slug}")
    public ApiResponse<SpecTemplateDto> getSpecTemplateBySlug(
            @PathVariable String slug,
            @RequestParam(defaultValue = "en") String locale
    ) {
        return ApiResponse.ok(specTemplateService.getActiveTemplateBySlug(slug, locale));
    }
}
