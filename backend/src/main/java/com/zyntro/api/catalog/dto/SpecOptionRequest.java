package com.zyntro.api.catalog.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SpecOptionRequest(
        @NotBlank @Size(max = 80) String value,
        @NotBlank @Size(max = 120) String labelEn,
        @NotBlank @Size(max = 120) String labelAr,
        boolean deprecated
) {
}
