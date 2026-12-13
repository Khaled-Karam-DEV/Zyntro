package com.zyntro.api.catalog.domain;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/** Single dynamic specification attribute definition inside a category spec template. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SpecFieldDefinition {
    private String key;
    private String labelEn;
    private String labelAr;
    private String groupEn;
    private String groupAr;
    private SpecFieldType dataType;
    private String unitEn;
    private String unitAr;
    private boolean required;
    private boolean filterable;
    private boolean comparable;
    @Builder.Default
    private List<SpecOption> allowedValues = new ArrayList<>();
    private BigDecimal minValue;
    private BigDecimal maxValue;
    private int sortOrder;
}
