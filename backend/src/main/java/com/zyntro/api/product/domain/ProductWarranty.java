package com.zyntro.api.product.domain;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Optional structured product warranty details; null on products without warranty coverage. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProductWarranty {
    private Integer durationMonths;
    private WarrantyType type;
    private String providerEn;
    private String providerAr;
    private String notesEn;
    private String notesAr;
}
