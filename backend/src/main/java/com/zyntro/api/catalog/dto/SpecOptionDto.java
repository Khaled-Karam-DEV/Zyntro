package com.zyntro.api.catalog.dto;

import com.zyntro.api.catalog.domain.SpecOption;

public record SpecOptionDto(
        String value,
        String label,
        boolean deprecated
) {
    public static SpecOptionDto from(SpecOption opt, boolean arabic) {
        return new SpecOptionDto(
                opt.getValue(),
                arabic ? opt.getLabelAr() : opt.getLabelEn(),
                opt.isDeprecated()
        );
    }
}
