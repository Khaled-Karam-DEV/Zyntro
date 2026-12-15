package com.zyntro.api.product.domain;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProductMediaItem {
    private String objectKey;
    private String url;
    private String altEn;
    private String altAr;
    private int sortOrder;
    private boolean primary;
}
