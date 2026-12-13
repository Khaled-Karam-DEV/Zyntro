package com.zyntro.api.catalog.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.Map;

public record SpecValidationRequest(
        @NotNull @Size(max = 100) Map<String, Object> specs,
        Boolean strict
) {
}
