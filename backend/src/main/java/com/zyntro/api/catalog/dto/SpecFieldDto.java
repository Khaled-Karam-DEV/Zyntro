package com.zyntro.api.catalog.dto;

import com.zyntro.api.catalog.domain.SpecFieldDefinition;
import com.zyntro.api.catalog.domain.SpecFieldType;

import java.math.BigDecimal;
import java.util.List;

public record SpecFieldDto(
        String key,
        String label,
        String group,
        SpecFieldType dataType,
        String unit,
        boolean required,
        boolean filterable,
        boolean comparable,
        List<SpecOptionDto> allowedValues,
        BigDecimal minValue,
        BigDecimal maxValue,
        int sortOrder
) {
    public static SpecFieldDto from(SpecFieldDefinition field, boolean arabic) {
        List<SpecOptionDto> options = field.getAllowedValues() == null
                ? List.of()
                : field.getAllowedValues().stream().map(o -> SpecOptionDto.from(o, arabic)).toList();
        return new SpecFieldDto(
                field.getKey(),
                arabic ? field.getLabelAr() : field.getLabelEn(),
                arabic ? field.getGroupAr() : field.getGroupEn(),
                field.getDataType(),
                arabic ? field.getUnitAr() : field.getUnitEn(),
                field.isRequired(),
                field.isFilterable(),
                field.isComparable(),
                options,
                field.getMinValue(),
                field.getMaxValue(),
                field.getSortOrder()
        );
    }
}
