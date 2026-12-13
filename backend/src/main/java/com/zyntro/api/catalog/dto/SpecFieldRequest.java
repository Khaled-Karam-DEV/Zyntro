package com.zyntro.api.catalog.dto;

import com.zyntro.api.catalog.domain.SpecFieldType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

public record SpecFieldRequest(
        @NotBlank @Size(max = 64) String key,
        @NotBlank @Size(max = 120) String labelEn,
        @NotBlank @Size(max = 120) String labelAr,
        @NotBlank @Size(max = 80) String groupEn,
        @NotBlank @Size(max = 80) String groupAr,
        @NotNull SpecFieldType dataType,
        @Size(max = 32) String unitEn,
        @Size(max = 32) String unitAr,
        boolean required,
        boolean filterable,
        boolean comparable,
        @Size(max = 100) List<@Valid SpecOptionRequest> allowedValues,
        BigDecimal minValue,
        BigDecimal maxValue,
        int sortOrder
) {
}
