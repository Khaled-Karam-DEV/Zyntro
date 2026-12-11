package com.zyntro.api.storefront.controller;

import com.zyntro.api.common.api.ApiResponse;
import com.zyntro.api.storefront.dto.FlashDealDto;
import com.zyntro.api.storefront.dto.FlashDealRequest;
import com.zyntro.api.storefront.dto.HeroBannerDto;
import com.zyntro.api.storefront.dto.HeroBannerRequest;
import com.zyntro.api.storefront.dto.MegaMenuNodeDto;
import com.zyntro.api.storefront.dto.MegaMenuNodeRequest;
import com.zyntro.api.storefront.service.HomepageService;
import com.zyntro.api.storefront.service.MegaMenuService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin")
@PreAuthorize("hasAnyRole('CATALOG_MANAGER', 'SUPER_ADMIN')")
@RequiredArgsConstructor
public class AdminStorefrontController {

    private final HomepageService homepageService;
    private final MegaMenuService megaMenuService;

    @PostMapping("/banners")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<HeroBannerDto> createBanner(@Valid @RequestBody HeroBannerRequest request) {
        return ApiResponse.ok(homepageService.createBanner(request), "Hero banner created.");
    }

    @PutMapping("/banners/{id}")
    public ApiResponse<HeroBannerDto> updateBanner(
            @PathVariable UUID id,
            @Valid @RequestBody HeroBannerRequest request
    ) {
        return ApiResponse.ok(homepageService.updateBanner(id, request), "Hero banner updated.");
    }

    @DeleteMapping("/banners/{id}")
    public ApiResponse<Void> deleteBanner(@PathVariable UUID id) {
        homepageService.deleteBanner(id);
        return ApiResponse.ok(null, "Hero banner deleted.");
    }

    @PostMapping("/mega-menu")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<MegaMenuNodeDto> createMegaMenuNode(@Valid @RequestBody MegaMenuNodeRequest request) {
        return ApiResponse.ok(megaMenuService.createNode(request), "Category node created.");
    }

    @PutMapping("/mega-menu/{id}")
    public ApiResponse<MegaMenuNodeDto> updateMegaMenuNode(
            @PathVariable UUID id,
            @Valid @RequestBody MegaMenuNodeRequest request
    ) {
        return ApiResponse.ok(megaMenuService.updateNode(id, request), "Category node updated.");
    }

    @DeleteMapping("/mega-menu/{id}")
    public ApiResponse<Void> deleteMegaMenuNode(@PathVariable UUID id) {
        megaMenuService.deleteNode(id);
        return ApiResponse.ok(null, "Category node deleted.");
    }

    @PostMapping("/deals")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<FlashDealDto> createDeal(@Valid @RequestBody FlashDealRequest request) {
        return ApiResponse.ok(homepageService.createDeal(request), "Flash deal created.");
    }

    @PutMapping("/deals/{id}")
    public ApiResponse<FlashDealDto> updateDeal(
            @PathVariable UUID id,
            @Valid @RequestBody FlashDealRequest request
    ) {
        return ApiResponse.ok(homepageService.updateDeal(id, request), "Flash deal updated.");
    }

    @DeleteMapping("/deals/{id}")
    public ApiResponse<Void> deleteDeal(@PathVariable UUID id) {
        homepageService.deleteDeal(id);
        return ApiResponse.ok(null, "Flash deal deleted.");
    }
}
