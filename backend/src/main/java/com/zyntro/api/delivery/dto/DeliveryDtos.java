package com.zyntro.api.delivery.dto;

import com.zyntro.api.delivery.domain.PickupStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public final class DeliveryDtos {

    private DeliveryDtos() {
    }

    public record DeliveryZoneDto(
            UUID id,
            UUID governorateId,
            String governorateCode,
            String governorateName,
            String code,
            String name,
            BigDecimal baseShippingFee,
            BigDecimal heavyApplianceSurcharge,
            BigDecimal freeShippingThreshold,
            int minEtaDays,
            int maxEtaDays,
            int heavyExtraDays,
            boolean codSupported,
            boolean homeDeliverySupported,
            boolean heavyDeliverySupported,
            BigDecimal centerLat,
            BigDecimal centerLng
    ) {
    }

    public record GovernorateWithZonesDto(
            UUID id,
            String code,
            String name,
            String region,
            List<DeliveryZoneDto> zones
    ) {
    }

    public record DeliveryZonesResponseDto(
            UUID defaultZoneId,
            String defaultGovernorateCode,
            List<GovernorateWithZonesDto> governorates
    ) {
    }

    public record NearestZoneDto(
            boolean inServiceArea,
            Double distanceKm,
            DeliveryZoneDto zone
    ) {
    }

    public record ReturnFaqDto(
            String question,
            String answer
    ) {
    }

    public record ReturnPolicyDto(
            int standardReturnDays,
            int defectiveExchangeDays,
            String headline,
            String summary,
            String heavyApplianceNote,
            List<ReturnFaqDto> faqs
    ) {
    }

    public record DeliveryEstimateDto(
            DeliveryZoneDto zone,
            String productSlug,
            String sku,
            int quantity,
            BigDecimal itemSubtotal,
            boolean inStock,
            boolean heavyAppliance,
            boolean deliveryAvailable,
            String unavailableReason,
            BigDecimal shippingFee,
            BigDecimal baseShippingFee,
            BigDecimal heavyApplianceSurcharge,
            boolean freeShipping,
            BigDecimal freeShippingThreshold,
            BigDecimal amountForFreeShipping,
            boolean codSupported,
            LocalDate earliestDeliveryDate,
            LocalDate latestDeliveryDate,
            String estimatedWindowText,
            String cutoffTimeCairo,
            boolean ordersBeforeCutoff,
            String handlingNote,
            ReturnPolicyDto returnPolicy
    ) {
    }

    public record PickupStoreDto(
            UUID id,
            String code,
            String name,
            String governorateCode,
            String governorateName,
            UUID zoneId,
            String address,
            String phone,
            String workingHours,
            BigDecimal latitude,
            BigDecimal longitude,
            Double distanceKm,
            PickupStatus pickupStatus,
            String pickupLabel,
            BigDecimal pickupFee,
            boolean heavyPickupSupported
    ) {
    }

    public record PickupStoresResponseDto(
            String productSlug,
            String sku,
            boolean heavyAppliance,
            int readyStoreCount,
            int totalStoreCount,
            List<PickupStoreDto> stores
    ) {
    }
}
