package com.zyntro.api.catalog.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.zyntro.api.catalog.cache.CatalogCacheService;
import com.zyntro.api.catalog.domain.SpecFieldDefinition;
import com.zyntro.api.catalog.domain.SpecFieldType;
import com.zyntro.api.catalog.domain.SpecTemplateDocument;
import com.zyntro.api.catalog.dto.AdminSpecTemplateDto;
import com.zyntro.api.catalog.dto.SpecFieldRequest;
import com.zyntro.api.catalog.dto.SpecTemplateRequest;
import com.zyntro.api.catalog.repository.CategoryRepository;
import com.zyntro.api.catalog.repository.SpecTemplateRepository;
import com.zyntro.api.common.exception.AppException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.OptimisticLockingFailureException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SpecTemplateServiceTest {

    @Mock
    private SpecTemplateRepository specTemplateRepository;
    @Mock
    private CategoryRepository categoryRepository;

    private int evictions;
    private SpecTemplateService service;

    @BeforeEach
    void setUp() {
        evictions = 0;
        CatalogCacheService cache = new CatalogCacheService() {
            @Override
            public <T> T getOrLoad(String keySuffix, TypeReference<T> typeRef, Supplier<T> loader) {
                return loader.get();
            }

            @Override
            public void evictAll() {
                evictions++;
            }
        };
        service = new SpecTemplateService(specTemplateRepository, categoryRepository, new SpecValidationService(), cache);
    }

    @Test
    void createTemplateRejectsDuplicateSlugAndCreatesVersion1() {
        when(specTemplateRepository.existsBySlug("phone-specs")).thenReturn(true);
        SpecFieldRequest field = new SpecFieldRequest(
                "ram_gb", "RAM", "الرام", "Perf", "الأداء", SpecFieldType.NUMBER,
                "GB", "جيجا", true, true, true, null, BigDecimal.valueOf(2), BigDecimal.valueOf(32), 1
        );
        SpecTemplateRequest req = new SpecTemplateRequest(
                "phone-specs", "Phone Specs", "مواصفات", null, null, true, List.of(field), null
        );
        assertEquals("SLUG_IN_USE", assertThrows(AppException.class, () -> service.createTemplate(req)).getErrorCode());

        when(specTemplateRepository.existsBySlug("phone-specs")).thenReturn(false);
        when(specTemplateRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        AdminSpecTemplateDto created = service.createTemplate(req);
        assertEquals(1, created.schemaVersion());
        assertEquals(1, evictions);
    }

    @Test
    void updateTemplateBlocksDeactivationBreakingChangeAndStaleVersion() {
        SpecFieldDefinition existingField = SpecFieldDefinition.builder()
                .key("ram_gb").labelEn("RAM").labelAr("الرام").groupEn("Perf").groupAr("الأداء")
                .dataType(SpecFieldType.NUMBER).unitEn("GB").unitAr("جيجا")
                .required(true).filterable(true).comparable(true)
                .allowedValues(List.of()).minValue(BigDecimal.valueOf(2)).maxValue(BigDecimal.valueOf(32)).sortOrder(1).build();
        SpecTemplateDocument existing = SpecTemplateDocument.builder()
                .id("t1").slug("phone-specs").nameEn("Phone").nameAr("هاتف")
                .schemaVersion(1).active(true).version(3L).fields(List.of(existingField)).build();

        when(specTemplateRepository.findById("t1")).thenReturn(Optional.of(existing));

        SpecFieldRequest sameFieldReq = new SpecFieldRequest(
                "ram_gb", "RAM", "الرام", "Perf", "الأداء", SpecFieldType.NUMBER,
                "GB", "جيجا", true, true, true, null, BigDecimal.valueOf(2), BigDecimal.valueOf(32), 1
        );
        SpecTemplateRequest staleReq = new SpecTemplateRequest(
                "phone-specs", "Phone", "هاتف", null, null, true, List.of(sameFieldReq), 2L
        );
        assertThrows(OptimisticLockingFailureException.class, () -> service.updateTemplate("t1", staleReq));

        // Blocking deactivation while assigned to categories
        when(categoryRepository.existsBySpecTemplateId("t1")).thenReturn(true);
        SpecTemplateRequest disableReq = new SpecTemplateRequest(
                "phone-specs", "Phone", "هاتف", null, null, false, List.of(sameFieldReq), 3L
        );
        assertEquals("TEMPLATE_IN_USE", assertThrows(
                AppException.class, () -> service.updateTemplate("t1", disableReq)
        ).getErrorCode());

        // Additive edit succeeds and bumps schemaVersion
        SpecFieldRequest secondFieldReq = new SpecFieldRequest(
                "network_5g", "5G", "5G", "Conn", "الاتصال", SpecFieldType.BOOLEAN,
                null, null, false, true, true, null, null, null, 2
        );
        when(specTemplateRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        AdminSpecTemplateDto updated = service.updateTemplate("t1", new SpecTemplateRequest(
                "phone-specs", "Phone", "هاتف", "Desc", "وصف", true, List.of(sameFieldReq, secondFieldReq), 3L
        ));
        assertEquals(2, updated.schemaVersion());
        assertEquals(1, evictions);
    }

    @Test
    void deleteTemplateGuardsAssignedAndDeletesUnused() {
        SpecTemplateDocument tmpl = SpecTemplateDocument.builder().id("t1").slug("phone-specs").build();
        when(specTemplateRepository.findById("t1")).thenReturn(Optional.of(tmpl));
        when(categoryRepository.existsBySpecTemplateId("t1")).thenReturn(true);
        assertEquals("TEMPLATE_IN_USE", assertThrows(AppException.class, () -> service.deleteTemplate("t1")).getErrorCode());

        when(categoryRepository.existsBySpecTemplateId("t1")).thenReturn(false);
        service.deleteTemplate("t1");
        verify(specTemplateRepository).delete(tmpl);
        assertEquals(1, evictions);
    }
}
