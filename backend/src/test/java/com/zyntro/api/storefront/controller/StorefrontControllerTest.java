package com.zyntro.api.storefront.controller;

import com.zyntro.api.auth.config.CorsProperties;
import com.zyntro.api.auth.config.JwtProperties;
import com.zyntro.api.auth.config.SecurityConfig;
import com.zyntro.api.auth.security.JwtAuthenticationFilter;
import com.zyntro.api.auth.security.JwtService;
import com.zyntro.api.auth.security.TokenBlacklistService;
import com.zyntro.api.common.api.PagedResponse;
import com.zyntro.api.common.exception.AppException;
import com.zyntro.api.common.exception.GlobalExceptionHandler;
import com.zyntro.api.storefront.dto.FlashDealDto;
import com.zyntro.api.storefront.dto.HeroBannerDto;
import com.zyntro.api.storefront.dto.HomepageResponse;
import com.zyntro.api.storefront.service.HomepageService;
import com.zyntro.api.storefront.service.MegaMenuService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = StorefrontController.class)
@Import({SecurityConfig.class, GlobalExceptionHandler.class, JwtAuthenticationFilter.class})
@EnableConfigurationProperties({CorsProperties.class, JwtProperties.class})
@TestPropertySource(properties = {
        "JWT_SECRET=zyntro-unit-test-secret-key-must-be-at-least-256-bits-long-12345",
        "POSTGRES_PASSWORD=test",
        "MONGO_PASSWORD=test",
        "REDIS_PASSWORD=test",
        "ZYNTRO_SMS_PROVIDER=mock"
})
class StorefrontControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private HomepageService homepageService;
    @MockitoBean
    private MegaMenuService megaMenuService;
    @MockitoBean
    private JwtService jwtService;
    @MockitoBean
    private TokenBlacklistService tokenBlacklistService;

    @Test
    void getHomepagePermitsPublicAccess() throws Exception {
        HomepageResponse response = new HomepageResponse(
                Instant.parse("2026-12-13T18:00:00Z"),
                "en",
                List.of(new HeroBannerDto(
                        UUID.randomUUID(), "Hero", "Sub", "/hero.jpg", "Shop", "/categories", null, true
                )),
                List.of(),
                List.of()
        );
        when(homepageService.getHomepage("en")).thenReturn(response);

        mockMvc.perform(get("/api/v1/homepage").param("locale", "en"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.locale").value("en"))
                .andExpect(jsonPath("$.data.banners[0].title").value("Hero"));
    }

    @Test
    void getCategoryItemsReturnsPagedItemsAnd404ForUnknownSlug() throws Exception {
        FlashDealDto deal = new FlashDealDto(
                UUID.randomUUID(), "phones", "Galaxy S25", "Samsung", "512GB", "smartphone",
                BigDecimal.valueOf(65000), BigDecimal.valueOf(59999), BigDecimal.valueOf(1667),
                BigDecimal.valueOf(4.9), 8, Instant.now().plusSeconds(3600)
        );
        when(megaMenuService.getCategoryItems("phones", "en", 0, 12))
                .thenReturn(new PagedResponse<>(List.of(deal), 0, 12, 1, 1, false, false));
        when(megaMenuService.getCategoryItems("missing", "en", 0, 12))
                .thenThrow(new AppException("CATEGORY_NOT_FOUND", "Category not found.", HttpStatus.NOT_FOUND));

        mockMvc.perform(get("/api/v1/categories/phones/items").param("locale", "en").param("page", "0").param("size", "12"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].title").value("Galaxy S25"))
                .andExpect(jsonPath("$.data.totalItems").value(1));

        mockMvc.perform(get("/api/v1/categories/missing/items"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("CATEGORY_NOT_FOUND"));
    }

    @Test
    void getCategoryItemsReturns400ForNonNumericPageParam() throws Exception {
        mockMvc.perform(get("/api/v1/categories/all/items").param("page", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("BAD_REQUEST"));
    }
}
