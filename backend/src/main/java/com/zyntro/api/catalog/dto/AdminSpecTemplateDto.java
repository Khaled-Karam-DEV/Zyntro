package com.zyntro.api.catalog.dto;

import com.zyntro.api.catalog.domain.SpecFieldDefinition;
import com.zyntro.api.catalog.domain.SpecTemplateDocument;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;

public record AdminSpecTemplateDto(
        String id,
        String slug,
        String nameEn,
        String nameAr,
        String descriptionEn,
        String descriptionAr,
        int schemaVersion,
        boolean active,
        List<SpecFieldDefinition> fields,
        Instant createdAt,
        Instant updatedAt,
        Long version
) {
    public static AdminSpecTemplateDto from(SpecTemplateDocument doc) {
        List<SpecFieldDefinition> sortedFields = doc.getFields() == null
                ? List.of()
                : doc.getFields().stream()
                .sorted(Comparator.comparingInt(SpecFieldDefinition::getSortOrder))
                .toList();
        return new AdminSpecTemplateDto(
                doc.getId(),
                doc.getSlug(),
                doc.getNameEn(),
                doc.getNameAr(),
                doc.getDescriptionEn(),
                doc.getDescriptionAr(),
                doc.getSchemaVersion(),
                doc.isActive(),
                sortedFields,
                doc.getCreatedAt(),
                doc.getUpdatedAt(),
                doc.getVersion()
        );
    }
}
