package com.zyntro.api.product.domain;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.CompoundIndexes;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Bilingual electronics product document stored in MongoDB zyntro_catalog.products. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "products")
@CompoundIndexes({
        @CompoundIndex(name = "uq_products_variants_sku", def = "{'variants.sku': 1}", unique = true),
        @CompoundIndex(name = "idx_products_status_cat_feat_created", def = "{'status': 1, 'categoryPathIds': 1, 'featured': -1, 'createdAt': -1}"),
        @CompoundIndex(name = "idx_products_status_brand_created", def = "{'status': 1, 'brandId': 1, 'createdAt': -1}"),
        @CompoundIndex(name = "idx_products_status_min_price", def = "{'status': 1, 'minPrice': 1}")
})
public class ProductDocument {

    @Id
    private String id;

    @Indexed(unique = true)
    private String slug;

    @Indexed
    @Builder.Default
    private List<String> previousSlugs = new ArrayList<>();

    @Indexed
    private String categoryId;

    @Indexed
    @Builder.Default
    private List<String> categoryPathIds = new ArrayList<>();

    @Indexed
    private String brandId;

    private String modelNumber;

    private String nameEn;
    private String nameAr;
    private String shortDescriptionEn;
    private String shortDescriptionAr;
    private String descriptionEn;
    private String descriptionAr;

    @Indexed
    @Builder.Default
    private ProductStatus status = ProductStatus.DRAFT;

    private boolean featured;

    @Builder.Default
    private List<ProductMediaItem> gallery = new ArrayList<>();

    @Builder.Default
    private List<ProductVariant> variants = new ArrayList<>();

    @Field(targetType = FieldType.DECIMAL128)
    private BigDecimal minPrice;

    @Field(targetType = FieldType.DECIMAL128)
    private BigDecimal maxPrice;

    private boolean hasDiscount;
    private boolean inStock;

    private String specTemplateId;
    private Integer specTemplateVersion;

    @Builder.Default
    private Map<String, Object> specs = new LinkedHashMap<>();

    @Builder.Default
    private List<ProductKeyFeatureGroup> keyFeatures = new ArrayList<>();

    private ProductWarranty warranty;

    @Builder.Default
    private RatingSummary ratingSummary = RatingSummary.empty();

    private Instant createdAt;
    private Instant updatedAt;

    @Version
    private Long version;
}
