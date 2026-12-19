package com.zyntro.api.product.controller;

import com.zyntro.api.auth.config.CorsProperties;
import com.zyntro.api.auth.config.JwtProperties;
import com.zyntro.api.auth.config.SecurityConfig;
import com.zyntro.api.auth.security.JwtAuthenticationFilter;
import com.zyntro.api.auth.security.JwtService;
import com.zyntro.api.auth.security.TokenBlacklistService;
import com.zyntro.api.common.api.PagedResponse;
import com.zyntro.api.common.exception.AppException;
import com.zyntro.api.common.exception.GlobalExceptionHandler;
import com.zyntro.api.product.dto.ProductCardDto;
import com.zyntro.api.product.dto.ProductComparisonDto;
import com.zyntro.api.product.dto.ProductDetailDto;
import com.zyntro.api.product.service.ProductComparisonService;
import com.zyntro.api.product.service.ProductService;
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
import java.util.Map;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = ProductController.class)
@Import({SecurityConfig.class, GlobalExceptionHandler.class, JwtAuthenticationFilter.class})
@EnableConfigurationProperties({CorsProperties.class, JwtProperties.class})
@TestPropertySource(properties = {
        "JWT_SECRET=zyntro-unit-test-secret-key-must-be-at-least-256-bits-long-12345",
        "POSTGRES_PASSWORD=test",
        "MONGO_PASSWORD=test",
        "REDIS_PASSWORD=test",
        "ZYNTRO_SMS_PROVIDER=mock"
})
class ProductControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ProductService productService;
    @MockitoBean
    private ProductComparisonService productComparisonService;
    @MockitoBean
    private JwtService jwtService;
    @MockitoBean
    private TokenBlacklistService tokenBlacklistService;

    @Test
    void publicProductListAndDetailAreAccessibleWithoutAuth() throws Exception {
        ProductCardDto card = new ProductCardDto(
                "p1", "iphone-16-pro", "Apple iPhone 16 Pro", "Titanium 5G", "A3293",
                "Apple", "apple", "5G Flagships", "5g-flagships",
                "http://localhost:9000/zyntro-media/products/seed/phones/iphone-16-pro-1.png",
                new BigDecimal("56999.00"), new BigDecimal("62499.00"), null, null,
                true, true, true, true, new BigDecimal("4.80"), 12
        );
        when(productService.listPublishedProducts("phones", null, null, null, "featured", "en", 0, 12))
                .thenReturn(new PagedResponse<>(List.of(card), 0, 12, 1, 1, false, false));

        ProductDetailDto detail = new ProductDetailDto(
                "p1", "iphone-16-pro", "iphone-16-pro", "Apple iPhone 16 Pro", "Titanium 5G", "Full description",
                "A3293", new ProductDetailDto.BrandSummaryDto("b1", "apple", "Apple", null),
                List.of(), List.of(), List.of(), "v1", List.of(), List.of(), null,
                new ProductDetailDto.RatingSummaryDto(new BigDecimal("4.80"), 12, 8, Map.of(5, 10)),
                Instant.now(), Instant.now()
        );
        when(productService.getPublishedProductBySlug("iphone-16-pro", "en")).thenReturn(detail);
        when(productService.getPublishedProductBySlug("missing", "en"))
                .thenThrow(new AppException("PRODUCT_NOT_FOUND", "Product not found.", HttpStatus.NOT_FOUND));

        mockMvc.perform(get("/api/v1/products").param("category", "phones"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.items[0].slug").value("iphone-16-pro"));

        mockMvc.perform(get("/api/v1/products/iphone-16-pro"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.canonicalSlug").value("iphone-16-pro"));

        mockMvc.perform(get("/api/v1/products/missing"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("PRODUCT_NOT_FOUND"));
    }

    @Test
    void compareEndpointReturnsComparisonAndRejectsInvalidSlugs() throws Exception {
        ProductComparisonDto comparison = new ProductComparisonDto(
                List.of(new ProductComparisonDto.ComparedProductDto(
                        "p1", "iphone-16-pro", "Apple iPhone 16 Pro", "Apple", "Smartphones",
                        "smartphones", "tpl-phones", "A3293", null,
                        new BigDecimal("56999.00"), new BigDecimal("62499.00"), null, null,
                        true, new BigDecimal("4.80"), 12, "24 Months Official", Map.of()
                )),
                List.of(),
                false,
                List.of(),
                Map.of()
        );
        when(productComparisonService.compareProducts("iphone-16-pro", "en")).thenReturn(comparison);
        when(productComparisonService.compareProducts("a,b,c,d,e", "en"))
                .thenThrow(new AppException("INVALID_COMPARE_SLUGS", "At most 4 products.", HttpStatus.BAD_REQUEST));

        mockMvc.perform(get("/api/v1/products/compare").param("slugs", "iphone-16-pro").param("locale", "en"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.products[0].slug").value("iphone-16-pro"));

        mockMvc.perform(get("/api/v1/products/compare").param("slugs", "a,b,c,d,e").param("locale", "en"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("INVALID_COMPARE_SLUGS"));
    }
}
