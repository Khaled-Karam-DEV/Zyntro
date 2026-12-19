package com.zyntro.api.payment.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "product_seller_offers")
@Getter
@Setter
@NoArgsConstructor
public class ProductSellerOffer {

    public static final String OFFER_SKU_MARKER = "__SLR_";

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "offer_sku", nullable = false, unique = true, length = 100)
    private String offerSku;

    @Column(name = "product_id", nullable = false)
    private UUID productId;

    @Column(name = "base_sku", nullable = false, length = 100)
    private String baseSku;

    @Column(name = "seller_code", nullable = false, length = 40)
    private String sellerCode;

    @Column(name = "seller_name_en", nullable = false, length = 120)
    private String sellerNameEn;

    @Column(name = "seller_name_ar", nullable = false, length = 120)
    private String sellerNameAr;

    @Column(name = "seller_rating", nullable = false, precision = 3, scale = 2)
    private BigDecimal sellerRating = new BigDecimal("4.80");

    @Column(name = "seller_review_count", nullable = false)
    private int sellerReviewCount = 0;

    @Column(name = "warranty_months", nullable = false)
    private int warrantyMonths = 12;

    @Column(name = "fulfilled_by_zyntro", nullable = false)
    private boolean fulfilledByZyntro = true;

    @Column(nullable = false)
    private boolean active = true;

    @Version
    @Column(nullable = false)
    private long version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        this.updatedAt = Instant.now();
    }

    public static boolean isOfferSku(String sku) {
        return sku != null && sku.toUpperCase(java.util.Locale.ROOT).contains(OFFER_SKU_MARKER);
    }
}
