package com.zyntro.api.search.controller;

import com.zyntro.api.auth.config.CorsProperties;
import com.zyntro.api.auth.config.JwtProperties;
import com.zyntro.api.auth.config.SecurityConfig;
import com.zyntro.api.auth.security.JwtAuthenticationFilter;
import com.zyntro.api.auth.security.JwtService;
import com.zyntro.api.auth.security.TokenBlacklistService;
import com.zyntro.api.catalog.domain.SpecFieldType;
import com.zyntro.api.common.exception.AppException;
import com.zyntro.api.common.exception.GlobalExceptionHandler;
import com.zyntro.api.product.dto.ProductCardDto;
import com.zyntro.api.search.dto.FacetOptionDto;
import com.zyntro.api.search.dto.PriceRangeFacetDto;
import com.zyntro.api.search.dto.ProductSuggestDto;
import com.zyntro.api.search.dto.SearchCategoryContextDto;
import com.zyntro.api.search.dto.SearchFacetsDto;
import com.zyntro.api.search.dto.SearchResponseDto;
import com.zyntro.api.search.dto.SearchSuggestResponseDto;
import com.zyntro.api.search.dto.SimpleSuggestRefDto;
import com.zyntro.api.search.dto.SpecFacetDto;
import com.zyntro.api.search.ratelimit.SearchRateLimiter;
import com.zyntro.api.search.service.SearchQueryService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.util.MultiValueMap;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = SearchController.class)
@Import({SecurityConfig.class, GlobalExceptionHandler.class, JwtAuthenticationFilter.class})
@EnableConfigurationProperties({CorsProperties.class, JwtProperties.class})
@TestPropertySource(properties = {
        "JWT_SECRET=zyntro-unit-test-secret-key-must-be-at-least-256-bits-long-12345",
        "POSTGRES_PASSWORD=test",
        "MONGO_PASSWORD=test",
        "REDIS_PASSWORD=test",
        "ZYNTRO_SMS_PROVIDER=mock"
})
class SearchControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private SearchQueryService searchQueryService;
    @MockitoBean
    private SearchRateLimiter searchRateLimiter;
    @MockitoBean
    private JwtService jwtService;
    @MockitoBean
    private TokenBlacklistService tokenBlacklistService;

    @SuppressWarnings("unchecked")
    @Test
    void publicSearchAndSuggestAcceptEmptyAndDynamicMultiValueParamsWithoutAuth() throws Exception {
        ProductCardDto card = new ProductCardDto(
                "p1", "iphone-16-pro", "Apple iPhone 16 Pro", "Titanium 5G", "A3293",
                "Apple", "apple", "5G Flagships", "5g-flagships",
                "http://localhost:9000/zyntro-media/p1.png",
                new BigDecimal("56999.00"), new BigDecimal("62499.00"), null, null,
                true, true, true, true, new BigDecimal("4.80"), 12
        );
        SearchResponseDto searchResp = new SearchResponseDto(
                List.of(card), 0, 12, 1L, 1, false, false, "iphone", "relevance", 4L, false,
                new SearchCategoryContextDto("phones", "Smartphones", null, "Smartphone specifications", null, true),
                new SearchFacetsDto(
                        List.of(new FacetOptionDto("phones", "Smartphones", 1L, true, 1)),
                        List.of(new FacetOptionDto("apple", "Apple", 1L, true, null)),
                        new PriceRangeFacetDto(new BigDecimal("25000"), new BigDecimal("70000"), null, null),
                        1L, 0L,
                        List.of(new SpecFacetDto(
                                "ram_gb", "RAM memory", "Performance", SpecFieldType.NUMBER, "GB",
                                List.of(), BigDecimal.valueOf(4), BigDecimal.valueOf(24),
                                List.of("8"), BigDecimal.valueOf(8), BigDecimal.valueOf(16)
                        ))
                )
        );
        when(searchQueryService.search(any(), any(), any(), any(), any(), any(), any(), any(), any(), anyInt(), anyInt(), any()))
                .thenReturn(searchResp);

        // Zero query params works cleanly
        mockMvc.perform(get("/api/v1/search"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.items[0].slug").value("iphone-16-pro"));

        // Repeatable and comma-separated dynamic params reach MultiValueMap intact
        mockMvc.perform(get("/api/v1/search")
                        .param("q", "iphone")
                        .param("category", "phones")
                        .param("brand", "apple,samsung")
                        .param("brand", "xiaomi")
                        .param("spec.ram_gb", "8")
                        .param("specMin.ram_gb", "8")
                        .param("specMax.ram_gb", "16")
                        .param("inStock", "true")
                        .param("locale", "en"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.resolvedCategory.slug").value("phones"))
                .andExpect(jsonPath("$.data.facets.specs[0].key").value("ram_gb"));

        ArgumentCaptor<MultiValueMap<String, String>> paramsCap = ArgumentCaptor.forClass(MultiValueMap.class);
        verify(searchQueryService).search(
                eq("iphone"), eq("phones"), isNull(), isNull(), eq(true), isNull(), isNull(),
                isNull(), eq("en"), eq(0), eq(12), paramsCap.capture()
        );
        assertEquals(List.of("apple,samsung", "xiaomi"), paramsCap.getValue().get("brand"));
        assertEquals(List.of("8"), paramsCap.getValue().get("spec.ram_gb"));
        assertEquals(List.of("8"), paramsCap.getValue().get("specMin.ram_gb"));

        SearchSuggestResponseDto suggestResp = new SearchSuggestResponseDto(
                "iphone",
                List.of(new ProductSuggestDto("p1", "iphone-16-pro", "Apple iPhone 16 Pro", "Apple", "Smartphones",
                        null, new BigDecimal("56999.00"), null, true)),
                List.of(new SimpleSuggestRefDto("phones", "Smartphones", 20L)),
                List.of(new SimpleSuggestRefDto("apple", "Apple", 12L)),
                false
        );
        when(searchQueryService.suggest("iphone", "en", 6)).thenReturn(suggestResp);

        mockMvc.perform(get("/api/v1/search/suggest")
                        .param("q", "iphone")
                        .param("locale", "en")
                        .param("limit", "6"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.products[0].slug").value("iphone-16-pro"))
                .andExpect(jsonPath("$.data.categories[0].slug").value("phones"))
                .andExpect(jsonPath("$.data.brands[0].slug").value("apple"));
    }

    @Test
    void enforcesIpRateLimitingOnSearchAndSuggest() throws Exception {
        doThrow(new AppException("SEARCH_RATE_LIMITED", "Rate limited", HttpStatus.TOO_MANY_REQUESTS))
                .when(searchRateLimiter).checkIpLimit(eq("suggest"), any());

        mockMvc.perform(get("/api/v1/search/suggest").param("q", "tv"))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.errorCode").value("SEARCH_RATE_LIMITED"));
    }
}
