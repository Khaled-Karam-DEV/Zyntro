package com.zyntro.api.product.domain;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Flexible bilingual variant option pair (text labels only, no hex swatches). */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VariantOption {
    private String nameEn;
    private String nameAr;
    private String valueEn;
    private String valueAr;
}
