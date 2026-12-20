package com.zyntro.api.storefront.controller;

import com.zyntro.api.admin.service.AdminAuditService;
import com.zyntro.api.auth.security.ZyntroPrincipal;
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
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin")
@PreAuthorize("hasAnyRole('CATALOG_MANAGER', 'SUPER_ADMIN')")
@RequiredArgsConstructor
public class AdminStorefrontController {

    private final HomepageService homepageService;
    private final MegaMenuService megaMenuService;
    private final AdminAuditService adminAuditService;

    @GetMapping("/banners")
    public ApiResponse<List<HeroBannerDto>> listBanners(@RequestParam(defaultValue = "en") String locale) {
        return ApiResponse.ok(homepageService.listAllBanners(locale));
    }

    @PostMapping("/banners")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<HeroBannerDto> createBanner(
            @AuthenticationPrincipal ZyntroPrincipal principal,
            @Valid @RequestBody HeroBannerRequest request
    ) {
        HeroBannerDto created = homepageService.createBanner(request);
        adminAuditService.record(principal, "BANNER_CREATE", "HERO_BANNER", created.id().toString(), null, created);
        return ApiResponse.ok(created, "Hero banner created.");
    }

    @PutMapping("/banners/{id}")
    public ApiResponse<HeroBannerDto> updateBanner(
            @AuthenticationPrincipal ZyntroPrincipal principal,
            @PathVariable UUID id,
            @Valid @RequestBody HeroBannerRequest request
    ) {
        HeroBannerDto updated = homepageService.updateBanner(id, request);
        adminAuditService.record(principal, "BANNER_UPDATE", "HERO_BANNER", id.toString(), null, updated);
        return ApiResponse.ok(updated, "Hero banner updated.");
    }

    @DeleteMapping("/banners/{id}")
    public ApiResponse<Void> deleteBanner(
            @AuthenticationPrincipal ZyntroPrincipal principal,
            @PathVariable UUID id
    ) {
        homepageService.deleteBanner(id);
        adminAuditService.record(principal, "BANNER_DELETE", "HERO_BANNER", id.toString(), null, null);
        return ApiResponse.ok(null, "Hero banner deleted.");
    }

    @PostMapping("/mega-menu")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<MegaMenuNodeDto> createMegaMenuNode(
            @AuthenticationPrincipal ZyntroPrincipal principal,
            @Valid @RequestBody MegaMenuNodeRequest request
    ) {
        MegaMenuNodeDto created = megaMenuService.createNode(request);
        adminAuditService.record(principal, "MEGA_MENU_CREATE", "MEGA_MENU_NODE", created.id().toString(), null, created);
        return ApiResponse.ok(created, "Category node created.");
    }

    @PutMapping("/mega-menu/{id}")
    public ApiResponse<MegaMenuNodeDto> updateMegaMenuNode(
            @AuthenticationPrincipal ZyntroPrincipal principal,
            @PathVariable UUID id,
            @Valid @RequestBody MegaMenuNodeRequest request
    ) {
        MegaMenuNodeDto updated = megaMenuService.updateNode(id, request);
        adminAuditService.record(principal, "MEGA_MENU_UPDATE", "MEGA_MENU_NODE", id.toString(), null, updated);
        return ApiResponse.ok(updated, "Category node updated.");
    }

    @DeleteMapping("/mega-menu/{id}")
    public ApiResponse<Void> deleteMegaMenuNode(
            @AuthenticationPrincipal ZyntroPrincipal principal,
            @PathVariable UUID id
    ) {
        megaMenuService.deleteNode(id);
        adminAuditService.record(principal, "MEGA_MENU_DELETE", "MEGA_MENU_NODE", id.toString(), null, null);
        return ApiResponse.ok(null, "Category node deleted.");
    }

    @GetMapping("/deals")
    public ApiResponse<List<FlashDealDto>> listDeals(@RequestParam(defaultValue = "en") String locale) {
        return ApiResponse.ok(homepageService.listAllDeals(locale));
    }

    @PostMapping("/deals")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<FlashDealDto> createDeal(
            @AuthenticationPrincipal ZyntroPrincipal principal,
            @Valid @RequestBody FlashDealRequest request
    ) {
        FlashDealDto created = homepageService.createDeal(request);
        adminAuditService.record(principal, "DEAL_CREATE", "FLASH_DEAL", created.id().toString(), null, created);
        return ApiResponse.ok(created, "Flash deal created.");
    }

    @PutMapping("/deals/{id}")
    public ApiResponse<FlashDealDto> updateDeal(
            @AuthenticationPrincipal ZyntroPrincipal principal,
            @PathVariable UUID id,
            @Valid @RequestBody FlashDealRequest request
    ) {
        FlashDealDto updated = homepageService.updateDeal(id, request);
        adminAuditService.record(principal, "DEAL_UPDATE", "FLASH_DEAL", id.toString(), null, updated);
        return ApiResponse.ok(updated, "Flash deal updated.");
    }

    @DeleteMapping("/deals/{id}")
    public ApiResponse<Void> deleteDeal(
            @AuthenticationPrincipal ZyntroPrincipal principal,
            @PathVariable UUID id
    ) {
        homepageService.deleteDeal(id);
        adminAuditService.record(principal, "DEAL_DELETE", "FLASH_DEAL", id.toString(), null, null);
        return ApiResponse.ok(null, "Flash deal deleted.");
    }
}
