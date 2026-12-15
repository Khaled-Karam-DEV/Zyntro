package com.zyntro.api.product.domain;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProductVariant {

    private String id;
    private String sku;
    private String labelEn;
    private String labelAr;

    @Builder.Default
    private List<VariantOption> options = new ArrayList<>();

    @Field(targetType = FieldType.DECIMAL128)
    private BigDecimal price;

    @Field(targetType = FieldType.DECIMAL128)
    private BigDecimal compareAtPrice;

    private int stockQuantity;

    @Builder.Default
    private boolean active = true;

    private boolean defaultVariant;

    @Builder.Default
    private List<String> imageKeys = new ArrayList<>();
}
