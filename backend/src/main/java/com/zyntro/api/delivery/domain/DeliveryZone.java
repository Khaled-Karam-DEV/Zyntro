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
@Table(name = "delivery_zones")
@Getter
@Setter
@NoArgsConstructor
public class DeliveryZone {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "governorate_id", nullable = false)
    private Governorate governorate;

    @Column(nullable = false, unique = true, length = 64)
    private String code;

    @Column(name = "name_en", nullable = false, length = 120)
    private String nameEn;

    @Column(name = "name_ar", nullable = false, length = 120)
    private String nameAr;

    @Column(name = "base_shipping_fee", nullable = false, precision = 12, scale = 2)
    private BigDecimal baseShippingFee;

    @Column(name = "heavy_appliance_surcharge", nullable = false, precision = 12, scale = 2)
    private BigDecimal heavyApplianceSurcharge;

    @Column(name = "free_shipping_threshold", precision = 12, scale = 2)
    private BigDecimal freeShippingThreshold;

    @Column(name = "min_eta_days", nullable = false)
    private int minEtaDays;

    @Column(name = "max_eta_days", nullable = false)
    private int maxEtaDays;

    @Column(name = "heavy_extra_days", nullable = false)
    private int heavyExtraDays;

    @Column(name = "cod_supported", nullable = false)
    private boolean codSupported = true;

    @Column(name = "home_delivery_supported", nullable = false)
    private boolean homeDeliverySupported = true;

    @Column(name = "heavy_delivery_supported", nullable = false)
    private boolean heavyDeliverySupported = true;

    @Column(name = "center_lat", nullable = false, precision = 10, scale = 7)
    private BigDecimal centerLat;

    @Column(name = "center_lng", nullable = false, precision = 10, scale = 7)
    private BigDecimal centerLng;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
