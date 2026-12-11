package com.zyntro.api.storefront.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "hero_banners")
@Getter
@Setter
@NoArgsConstructor
public class HeroBanner {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "title_en", nullable = false, length = 200)
    private String titleEn;

    @Column(name = "title_ar", nullable = false, length = 200)
    private String titleAr;

    @Column(name = "subtitle_en", nullable = false, length = 500)
    private String subtitleEn;

    @Column(name = "subtitle_ar", nullable = false, length = 500)
    private String subtitleAr;

    @Column(name = "image_url", nullable = false, length = 500)
    private String imageUrl;

    @Column(name = "cta_label_en", nullable = false, length = 80)
    private String ctaLabelEn;

    @Column(name = "cta_label_ar", nullable = false, length = 80)
    private String ctaLabelAr;

    @Column(name = "cta_link", nullable = false, length = 255)
    private String ctaLink;

    @Column(name = "starts_at")
    private Instant startsAt;

    @Column(name = "ends_at")
    private Instant endsAt;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder = 0;

    @Column(name = "is_default", nullable = false)
    private boolean defaultBanner = false;

    @Column(nullable = false)
    private boolean active = true;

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

    public boolean isScheduledActive(Instant now) {
        if (!active) {
            return false;
        }
        boolean started = startsAt == null || !startsAt.isAfter(now);
        boolean notEnded = endsAt == null || endsAt.isAfter(now);
        return started && notEnded;
    }
}
