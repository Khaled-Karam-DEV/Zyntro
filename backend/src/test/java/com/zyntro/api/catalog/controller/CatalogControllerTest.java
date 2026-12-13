package com.zyntro.api.catalog.controller;

import com.zyntro.api.auth.config.CorsProperties;
import com.zyntro.api.auth.config.JwtProperties;
import com.zyntro.api.auth.config.SecurityConfig;
import com.zyntro.api.auth.security.JwtAuthenticationFilter;
import com.zyntro.api.auth.security.JwtService;
import com.zyntro.api.auth.security.TokenBlacklistService;
import com.zyntro.api.catalog.dto.CategoryDetailDto;
import com.zyntro.api.catalog.dto.CategoryTreeNodeDto;
import com.zyntro.api.catalog.service.CatalogBrandService;
import com.zyntro.api.catalog.service.CatalogCategoryService;
import com.zyntro.api.catalog.service.SpecTemplateService;
import com.zyntro.api.common.exception.AppException;
import com.zyntro.api.common.exception.GlobalExceptionHandler;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = CatalogController.class)
@Import({SecurityConfig.class, GlobalExceptionHandler.class, JwtAuthenticationFilter.class})
@EnableConfigurationProperties({CorsProperties.class, JwtProperties.class})
@TestPropertySource(properties = {
        "JWT_SECRET=zyntro-unit-test-secret-key-must-be-at-least-256-bits-long-12345",
        "POSTGRES_PASSWORD=test",
        "MONGO_PASSWORD=test",
        "REDIS_PASSWORD=test",
        "ZYNTRO_SMS_PROVIDER=mock"
})
class CatalogControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CatalogCategoryService categoryService;
    @MockitoBean
    private CatalogBrandService brandService;
    @MockitoBean
    private SpecTemplateService specTemplateService;
    @MockitoBean
    private JwtService jwtService;
    @MockitoBean
    private TokenBlacklistService tokenBlacklistService;

    @Test
    void publicCatalogTreeAndDetailAreAccessibleWithoutAuth() throws Exception {
        when(categoryService.getCategoryTree("en")).thenReturn(List.of(
                new CategoryTreeNodeDto(
                        "phones", "phones", "Smartphones", "Flagships", "smartphone",
                        null, 1, "tmpl-phone", 0, 1, List.of()
                )
        ));
        when(categoryService.getCategoryDetail("phones", "en")).thenReturn(
                new CategoryDetailDto(
                        "phones", "phones", "phones", null, 1, "Smartphones", "Flagships",
                        "smartphone", null, 0, null, null, List.of(), List.of()
                )
        );
        when(categoryService.getCategoryDetail("unknown", "en"))
                .thenThrow(new AppException("CATEGORY_NOT_FOUND", "Category not found.", HttpStatus.NOT_FOUND));

        mockMvc.perform(get("/api/v1/catalog/categories/tree").param("locale", "en"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].slug").value("phones"));

        mockMvc.perform(get("/api/v1/catalog/categories/phones").param("locale", "en"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.canonicalSlug").value("phones"));

        mockMvc.perform(get("/api/v1/catalog/categories/unknown"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("CATEGORY_NOT_FOUND"));
    }
}
