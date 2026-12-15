package com.zyntro.api.product.domain;

import jakarta.validation.constraints.Size;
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

    @Size(max = 160, message = "Key feature English title must not exceed 160 characters.")
    private String titleEn;

    @Size(max = 160, message = "Key feature Arabic title must not exceed 160 characters.")
    private String titleAr;

    @Builder.Default
    @Size(max = 12, message = "Key feature group supports at most 12 English bullets.")
    private List<@Size(max = 400, message = "Key feature bullet must not exceed 400 characters.") String> bulletsEn = new ArrayList<>();

    @Builder.Default
    @Size(max = 12, message = "Key feature group supports at most 12 Arabic bullets.")
    private List<@Size(max = 400, message = "Key feature bullet must not exceed 400 characters.") String> bulletsAr = new ArrayList<>();
}
