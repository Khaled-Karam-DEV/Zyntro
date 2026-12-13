package com.zyntro.api.catalog.service;

import com.zyntro.api.catalog.domain.SpecFieldDefinition;
import com.zyntro.api.catalog.domain.SpecFieldType;
import com.zyntro.api.catalog.domain.SpecOption;
import com.zyntro.api.catalog.domain.SpecTemplateDocument;
import com.zyntro.api.catalog.dto.SpecFieldRequest;
import com.zyntro.api.catalog.dto.SpecValidationResultDto;
import com.zyntro.api.common.exception.AppException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SpecValidationServiceTest {

    private final SpecValidationService service = new SpecValidationService();

    @Test
    void validateSpecsAcceptsValidTypedPayloadAndChecksStrictVsNonStrict() {
        SpecTemplateDocument template = sampleSmartphoneTemplate();

        Map<String, Object> validSpecs = Map.of(
                "ram_gb", 12,
                "network_5g", true,
                "display_type", "OLED",
                "hdr_formats", List.of("DOLBY_VISION", "HDR10_PLUS"),
                "notes", "Titanium frame"
        );
        SpecValidationResultDto result = service.validateSpecs(template, "5g-flagships", "phones", validSpecs, true);
        assertTrue(result.valid());
        assertTrue(result.fieldErrors().isEmpty());
        assertEquals("phones", result.inheritedFromCategorySlug());

        Map<String, Object> withUnknown = new LinkedHashMap<>(validSpecs);
        withUnknown.put("custom_field", "extra");
        SpecValidationResultDto strictFail = service.validateSpecs(template, "5g-flagships", "phones", withUnknown, true);
        assertFalse(strictFail.valid());
        assertTrue(strictFail.fieldErrors().containsKey("custom_field"));

        SpecValidationResultDto nonStrictPass = service.validateSpecs(template, "5g-flagships", "phones", withUnknown, false);
        assertTrue(nonStrictPass.valid());
        assertEquals(1, nonStrictPass.warnings().size());
    }

    @Test
    void validateSpecsRejectsMissingCoercionBoundsDeprecatedAndDuplicates() {
        SpecTemplateDocument template = sampleSmartphoneTemplate();

        Map<String, Object> badSpecs = Map.of(
                "ram_gb", "12",               // string coercion rejected
                "network_5g", "yes",            // non-boolean rejected
                "display_type", "PLASMA_OLD",   // deprecated option rejected
                "hdr_formats", List.of("HDR10_PLUS", "HDR10_PLUS") // duplicate multi-enum
        );

        SpecValidationResultDto result = service.validateSpecs(template, "phones", null, badSpecs, true);
        assertFalse(result.valid());
        assertTrue(result.fieldErrors().containsKey("ram_gb"));
        assertTrue(result.fieldErrors().containsKey("network_5g"));
        assertTrue(result.fieldErrors().containsKey("display_type"));
        assertTrue(result.fieldErrors().containsKey("hdr_formats"));

        Map<String, Object> outOfRange = Map.of("ram_gb", 1, "network_5g", true, "display_type", "OLED");
        SpecValidationResultDto rangeResult = service.validateSpecs(template, "phones", null, outOfRange, true);
        assertFalse(rangeResult.valid());
        assertTrue(rangeResult.fieldErrors().get("ram_gb").contains("below minimum"));
    }

    @Test
    void validateTemplateDefinitionRejectsMalformedSchemas() {
        SpecFieldRequest num1 = new SpecFieldRequest(
                "ram_gb", "RAM", "الرام", "Perf", "الأداء", SpecFieldType.NUMBER,
                "GB", "جيجا", true, true, true, null, BigDecimal.valueOf(32), BigDecimal.valueOf(8), 1
        );
        AppException minMaxErr = assertThrows(AppException.class, () -> service.validateTemplateDefinition(List.of(num1)));
        assertEquals("INVALID_SPEC_TEMPLATE", minMaxErr.getErrorCode());

        SpecFieldRequest emptyEnum = new SpecFieldRequest(
                "panel", "Panel", "الشاشة", "Display", "العرض", SpecFieldType.ENUM,
                null, null, true, true, true, List.of(), null, null, 1
        );
        assertThrows(AppException.class, () -> service.validateTemplateDefinition(List.of(emptyEnum)));

        SpecFieldRequest duplicateA = new SpecFieldRequest(
                "ram_gb", "RAM", "الرام", "Perf", "الأداء", SpecFieldType.NUMBER,
                "GB", "جيجا", true, true, true, null, BigDecimal.ONE, BigDecimal.TEN, 1
        );
        SpecFieldRequest duplicateB = new SpecFieldRequest(
                "ram_gb", "RAM 2", "الرام 2", "Perf", "الأداء", SpecFieldType.NUMBER,
                "GB", "جيجا", false, false, false, null, BigDecimal.ONE, BigDecimal.TEN, 2
        );
        assertThrows(AppException.class, () -> service.validateTemplateDefinition(List.of(duplicateA, duplicateB)));
    }

    @Test
    void validateCompatibilityOnInUseUpdateBlocksBreakingChangesAllowsAdditive() {
        SpecTemplateDocument existing = sampleSmartphoneTemplate();

        // Additive edit + deprecating an option passes
        List<SpecFieldDefinition> compatible = new java.util.ArrayList<>(existing.getFields());
        compatible.add(SpecFieldDefinition.builder()
                .key("wifi_7").labelEn("Wi-Fi 7").labelAr("واي فاي 7")
                .groupEn("Connectivity").groupAr("الاتصال").dataType(SpecFieldType.BOOLEAN)
                .required(false).filterable(true).comparable(true).sortOrder(10).build());
        service.validateCompatibilityOnInUseUpdate(existing, compatible);

        // Removing a field while in use fails with 409
        List<SpecFieldDefinition> removed = existing.getFields().subList(0, existing.getFields().size() - 1);
        AppException removedEx = assertThrows(
                AppException.class,
                () -> service.validateCompatibilityOnInUseUpdate(existing, removed)
        );
        assertEquals("TEMPLATE_BREAKING_CHANGE", removedEx.getErrorCode());

        // Tightening numeric bounds while in use fails with 409
        List<SpecFieldDefinition> narrowed = existing.getFields().stream()
                .map(f -> f.getKey().equals("ram_gb")
                        ? SpecFieldDefinition.builder()
                                .key(f.getKey()).labelEn(f.getLabelEn()).labelAr(f.getLabelAr())
                                .groupEn(f.getGroupEn()).groupAr(f.getGroupAr()).dataType(f.getDataType())
                                .minValue(BigDecimal.valueOf(8)).maxValue(f.getMaxValue()).sortOrder(f.getSortOrder()).build()
                        : f)
                .toList();
        assertThrows(AppException.class, () -> service.validateCompatibilityOnInUseUpdate(existing, narrowed));
    }

    private SpecTemplateDocument sampleSmartphoneTemplate() {
        return SpecTemplateDocument.builder()
                .id("tmpl-1")
                .slug("smartphone-specs")
                .schemaVersion(1)
                .active(true)
                .fields(List.of(
                        SpecFieldDefinition.builder()
                                .key("ram_gb").labelEn("RAM").labelAr("الرام").groupEn("Perf").groupAr("الأداء")
                                .dataType(SpecFieldType.NUMBER).minValue(BigDecimal.valueOf(2)).maxValue(BigDecimal.valueOf(32))
                                .required(true).filterable(true).comparable(true).sortOrder(1).build(),
                        SpecFieldDefinition.builder()
                                .key("network_5g").labelEn("5G").labelAr("5G").groupEn("Conn").groupAr("الاتصال")
                                .dataType(SpecFieldType.BOOLEAN).required(true).filterable(true).comparable(true).sortOrder(2).build(),
                        SpecFieldDefinition.builder()
                                .key("display_type").labelEn("Display").labelAr("الشاشة").groupEn("Display").groupAr("الشاشة")
                                .dataType(SpecFieldType.ENUM).required(true)
                                .allowedValues(List.of(
                                        SpecOption.builder().value("OLED").labelEn("OLED").labelAr("OLED").deprecated(false).build(),
                                        SpecOption.builder().value("PLASMA_OLD").labelEn("Legacy").labelAr("قديم").deprecated(true).build()
                                )).sortOrder(3).build(),
                        SpecFieldDefinition.builder()
                                .key("hdr_formats").labelEn("HDR").labelAr("HDR").groupEn("Picture").groupAr("الصورة")
                                .dataType(SpecFieldType.MULTI_ENUM).required(false)
                                .allowedValues(List.of(
                                        SpecOption.builder().value("DOLBY_VISION").labelEn("Dolby Vision").labelAr("Dolby Vision").deprecated(false).build(),
                                        SpecOption.builder().value("HDR10_PLUS").labelEn("HDR10+").labelAr("HDR10+").deprecated(false).build()
                                )).sortOrder(4).build(),
                        SpecFieldDefinition.builder()
                                .key("notes").labelEn("Notes").labelAr("ملاحظات").groupEn("Other").groupAr("أخرى")
                                .dataType(SpecFieldType.TEXT).required(false).sortOrder(5).build()
                ))
                .build();
    }
}
