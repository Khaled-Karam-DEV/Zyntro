package com.zyntro.api.product.domain;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/** Structured bilingual key-feature highlight group displayed on product detail pages. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProductKeyFeatureGroup {

    private String titleEn;
    private String titleAr;

    @Builder.Default
    private List<String> bulletsEn = new ArrayList<>();

    @Builder.Default
    private List<String> bulletsAr = new ArrayList<>();
}
