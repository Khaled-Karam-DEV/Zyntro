package com.zyntro.api.catalog.domain;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Canonical option with localized labels for ENUM and MULTI_ENUM spec fields. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SpecOption {
    private String value;
    private String labelEn;
    private String labelAr;
    private boolean deprecated;
}
