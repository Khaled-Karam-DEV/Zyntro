package com.zyntro.api.catalog.dto;

import jakarta.validation.constraints.Size;

public record CategoryMoveRequest(
        @Size(max = 64) String newParentId,
        Integer sortOrder,
        Long version
) {
}
