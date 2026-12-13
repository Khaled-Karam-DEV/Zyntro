package com.zyntro.api.catalog.controller;

import com.zyntro.api.catalog.dto.AdminBrandDto;
import com.zyntro.api.catalog.dto.AdminCategoryDto;
import com.zyntro.api.catalog.dto.AdminSpecTemplateDto;
import com.zyntro.api.catalog.dto.BrandRequest;
import com.zyntro.api.catalog.dto.CategoryMoveRequest;
import com.zyntro.api.catalog.dto.CategoryRequest;
import com.zyntro.api.catalog.dto.SpecTemplateRequest;
import com.zyntro.api.catalog.dto.SpecValidationRequest;
import com.zyntro.api.catalog.dto.SpecValidationResultDto;
import com.zyntro.api.catalog.service.CatalogBrandService;
import com.zyntro.api.catalog.service.CatalogCategoryService;
import com.zyntro.api.catalog.service.SpecTemplateService;
import com.zyntro.api.common.api.ApiResponse;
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

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/catalog")
@PreAuthorize("hasAnyRole('CATALOG_MANAGER', 'SUPER_ADMIN')")
@RequiredArgsConstructor
public class AdminCatalogController {

    private final CatalogCategoryService categoryService;
    private final CatalogBrandService brandService;
    private final SpecTemplateService specTemplateService;

    @GetMapping("/categories")
    public ApiResponse<List<AdminCategoryDto>> listCategories() {
        return ApiResponse.ok(categoryService.listAllAdmin());
    }

    @PostMapping("/categories")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<AdminCategoryDto> createCategory(@Valid @RequestBody CategoryRequest request) {
        return ApiResponse.ok(categoryService.createCategory(request), "Category created.");
    }

    @PutMapping("/categories/{id}")
    public ApiResponse<AdminCategoryDto> updateCategory(
            @PathVariable String id,
            @Valid @RequestBody CategoryRequest request
    ) {
        return ApiResponse.ok(categoryService.updateCategory(id, request), "Category updated.");
    }

    @PatchMapping("/categories/{id}/move")
    public ApiResponse<AdminCategoryDto> moveCategory(
            @PathVariable String id,
            @Valid @RequestBody CategoryMoveRequest request
    ) {
        return ApiResponse.ok(categoryService.moveCategory(id, request), "Category moved.");
    }

    @PatchMapping("/categories/{id}/active")
    public ApiResponse<AdminCategoryDto> setCategoryActive(
            @PathVariable String id,
            @RequestParam boolean active,
            @RequestParam(defaultValue = "false") boolean cascade,
            @RequestParam(required = false) Long version
    ) {
        return ApiResponse.ok(categoryService.setActive(id, active, cascade, version), "Category status updated.");
    }

    @DeleteMapping("/categories/{id}")
    public ApiResponse<Void> deleteCategory(@PathVariable String id) {
        categoryService.deleteCategory(id);
        return ApiResponse.ok(null, "Category deleted.");
    }

    @PostMapping("/categories/{id}/validate-specs")
    public ApiResponse<SpecValidationResultDto> validateCategorySpecs(
            @PathVariable String id,
            @Valid @RequestBody SpecValidationRequest request
    ) {
        return ApiResponse.ok(categoryService.validateCategorySpecs(id, request));
    }

    @GetMapping("/brands")
    public ApiResponse<List<AdminBrandDto>> listBrands() {
        return ApiResponse.ok(brandService.listAllAdmin());
    }

    @PostMapping("/brands")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<AdminBrandDto> createBrand(@Valid @RequestBody BrandRequest request) {
        return ApiResponse.ok(brandService.createBrand(request), "Brand created.");
    }

    @PutMapping("/brands/{id}")
    public ApiResponse<AdminBrandDto> updateBrand(
            @PathVariable String id,
            @Valid @RequestBody BrandRequest request
    ) {
        return ApiResponse.ok(brandService.updateBrand(id, request), "Brand updated.");
    }

    @DeleteMapping("/brands/{id}")
    public ApiResponse<Void> deleteBrand(@PathVariable String id) {
        brandService.deleteBrand(id);
        return ApiResponse.ok(null, "Brand deleted.");
    }

    @GetMapping("/spec-templates")
    public ApiResponse<List<AdminSpecTemplateDto>> listSpecTemplates() {
        return ApiResponse.ok(specTemplateService.listAllAdmin());
    }

    @PostMapping("/spec-templates")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<AdminSpecTemplateDto> createSpecTemplate(@Valid @RequestBody SpecTemplateRequest request) {
        return ApiResponse.ok(specTemplateService.createTemplate(request), "Spec template created.");
    }

    @PutMapping("/spec-templates/{id}")
    public ApiResponse<AdminSpecTemplateDto> updateSpecTemplate(
            @PathVariable String id,
            @Valid @RequestBody SpecTemplateRequest request
    ) {
        return ApiResponse.ok(specTemplateService.updateTemplate(id, request), "Spec template updated.");
    }

    @DeleteMapping("/spec-templates/{id}")
    public ApiResponse<Void> deleteSpecTemplate(@PathVariable String id) {
        specTemplateService.deleteTemplate(id);
        return ApiResponse.ok(null, "Spec template deleted.");
    }
}
