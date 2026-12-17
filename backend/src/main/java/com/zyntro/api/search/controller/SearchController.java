package com.zyntro.api.search.controller;

import com.zyntro.api.common.api.ApiResponse;
import com.zyntro.api.search.dto.SearchResponseDto;
import com.zyntro.api.search.dto.SearchSuggestResponseDto;
import com.zyntro.api.search.ratelimit.SearchRateLimiter;
import com.zyntro.api.search.service.SearchQueryService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;

@RestController
@RequestMapping("/api/v1/search")
@RequiredArgsConstructor
public class SearchController {

    private final SearchQueryService searchQueryService;
    private final SearchRateLimiter searchRateLimiter;

    @GetMapping
    public ApiResponse<SearchResponseDto> searchProducts(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice,
            @RequestParam(required = false) Boolean inStock,
            @RequestParam(required = false) Boolean discounted,
            @RequestParam(required = false) BigDecimal minRating,
            @RequestParam(required = false) String sort,
            @RequestParam(defaultValue = "en") String locale,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size,
            @RequestParam(required = false) MultiValueMap<String, String> allParams,
            HttpServletRequest httpRequest
    ) {
        searchRateLimiter.checkIpLimit("search", httpRequest.getRemoteAddr());
        return ApiResponse.ok(searchQueryService.search(
                q, category, minPrice, maxPrice, inStock, discounted, minRating, sort, locale, page, size, allParams
        ));
    }

    @GetMapping("/suggest")
    public ApiResponse<SearchSuggestResponseDto> suggest(
            @RequestParam(required = false, defaultValue = "") String q,
            @RequestParam(defaultValue = "en") String locale,
            @RequestParam(defaultValue = "5") int limit,
            HttpServletRequest httpRequest
    ) {
        searchRateLimiter.checkIpLimit("suggest", httpRequest.getRemoteAddr());
        return ApiResponse.ok(searchQueryService.suggest(q, locale, limit));
    }
}
