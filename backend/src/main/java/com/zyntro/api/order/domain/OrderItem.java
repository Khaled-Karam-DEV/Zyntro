package com.zyntro.api.order.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "order_items")
@Getter
@Setter
@NoArgsConstructor
public class OrderItem {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "order_id", nullable = false)
    private UUID orderId;

    @Column(name = "product_id", nullable = false)
    private UUID productId;

    @Column(name = "product_slug", nullable = false, length = 160)
    private String productSlug;

    @Column(nullable = false, length = 100)
    private String sku;

    @Column(name = "title_en", nullable = false, length = 255)
    private String titleEn;

    @Column(name = "title_ar", nullable = false, length = 255)
    private String titleAr;

    @Column(name = "variant_label_en", length = 160)
    private String variantLabelEn;

    @Column(name = "variant_label_ar", length = 160)
    private String variantLabelAr;

    @Column(name = "image_url", length = 500)
    private String imageUrl;

    @Column(name = "category_slug", length = 120)
    private String categorySlug;

    @Column(name = "brand_slug", length = 120)
    private String brandSlug;

    @Column(name = "unit_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal unitPrice;

    @Column(nullable = false)
    private int quantity;

    @Column(name = "line_total", nullable = false, precision = 12, scale = 2)
    private BigDecimal lineTotal;

    @Column(name = "heavy_appliance", nullable = false)
    private boolean heavyAppliance = false;

    @Column(name = "seller_code", length = 40)
    private String sellerCode;

    @Column(name = "seller_name_en", length = 120)
    private String sellerNameEn;

    @Column(name = "seller_name_ar", length = 120)
    private String sellerNameAr;

    @Column(name = "fulfilled_by_zyntro", nullable = false)
    private boolean fulfilledByZyntro = true;
}
