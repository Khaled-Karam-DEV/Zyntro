package com.zyntro.api.catalog.dto;

import jakarta.validation.constraints.NotNull;

import java.util.Map;

public record SpecValidationRequest(
        @NotNull Map<String, Object> specs,
        Boolean strict
) {
}
