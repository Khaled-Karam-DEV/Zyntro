package com.zyntro.api.delivery.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "store_branches")
@Getter
@Setter
@NoArgsConstructor
public class StoreBranch {

    @Id
    private UUID id;

    @Column(nullable = false, unique = true, length = 64)
    private String code;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "governorate_id", nullable = false)
    private Governorate governorate;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "zone_id")
    private DeliveryZone zone;

    @Column(name = "name_en", nullable = false, length = 140)
    private String nameEn;

    @Column(name = "name_ar", nullable = false, length = 140)
    private String nameAr;

    @Column(name = "address_en", nullable = false, length = 300)
    private String addressEn;

    @Column(name = "address_ar", nullable = false, length = 300)
    private String addressAr;

    @Column(nullable = false, length = 32)
    private String phone;

    @Column(name = "working_hours_en", nullable = false, length = 160)
    private String workingHoursEn;

    @Column(name = "working_hours_ar", nullable = false, length = 160)
    private String workingHoursAr;

    @Column(nullable = false, precision = 10, scale = 7)
    private BigDecimal latitude;

    @Column(nullable = false, precision = 10, scale = 7)
    private BigDecimal longitude;

    @Column(name = "pickup_enabled", nullable = false)
    private boolean pickupEnabled = true;

    @Column(name = "heavy_pickup_enabled", nullable = false)
    private boolean heavyPickupEnabled = true;

    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
