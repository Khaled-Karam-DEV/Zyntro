package com.zyntro.api.catalog.dto;

import com.zyntro.api.catalog.domain.SpecFieldDefinition;
import com.zyntro.api.catalog.domain.SpecTemplateDocument;

import java.util.Comparator;
import java.util.List;

public record SpecTemplateDto(
        String id,
        String slug,
        String name,
        String description,
        int schemaVersion,
        List<SpecFieldDto> fields
) {
    public static SpecTemplateDto from(SpecTemplateDocument doc, boolean arabic) {
        List<SpecFieldDto> fields = doc.getFields() == null
                ? List.of()
                : doc.getFields().stream()
                .sorted(Comparator.comparingInt(SpecFieldDefinition::getSortOrder))
                .map(f -> SpecFieldDto.from(f, arabic))
                .toList();
        return new SpecTemplateDto(
                doc.getId(),
                doc.getSlug(),
                arabic ? doc.getNameAr() : doc.getNameEn(),
                arabic ? doc.getDescriptionAr() : doc.getDescriptionEn(),
                doc.getSchemaVersion(),
                fields
        );
    }
}
