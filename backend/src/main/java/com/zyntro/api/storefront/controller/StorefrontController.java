package com.zyntro.api.storefront.controller;

import com.zyntro.api.common.api.ApiResponse;
import com.zyntro.api.common.api.PagedResponse;
import com.zyntro.api.storefront.dto.FlashDealDto;
import com.zyntro.api.storefront.dto.HomepageResponse;
import com.zyntro.api.storefront.dto.MegaMenuNodeDto;
import com.zyntro.api.storefront.service.HomepageService;
import com.zyntro.api.storefront.service.MegaMenuService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class StorefrontController {

    private final HomepageService homepageService;
    private final MegaMenuService megaMenuService;

    @GetMapping("/homepage")
    public ApiResponse<HomepageResponse> getHomepage(
            @RequestParam(defaultValue = "en") String locale
    ) {
        return ApiResponse.ok(homepageService.getHomepage(locale));
    }

    @GetMapping("/mega-menu")
    public ApiResponse<List<MegaMenuNodeDto>> getMegaMenu(
            @RequestParam(defaultValue = "en") String locale
    ) {
        return ApiResponse.ok(megaMenuService.getMegaMenu(locale));
    }

    @GetMapping("/deals/flash")
    public ApiResponse<List<FlashDealDto>> getFlashDeals(
            @RequestParam(defaultValue = "en") String locale
    ) {
        return ApiResponse.ok(homepageService.getActiveFlashDeals(locale));
    }

    @GetMapping("/categories/{slug}/items")
    public ApiResponse<PagedResponse<FlashDealDto>> getCategoryItems(
            @PathVariable String slug,
            @RequestParam(defaultValue = "en") String locale,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size
    ) {
        return ApiResponse.ok(megaMenuService.getCategoryItems(slug, locale, page, size));
    }
}
