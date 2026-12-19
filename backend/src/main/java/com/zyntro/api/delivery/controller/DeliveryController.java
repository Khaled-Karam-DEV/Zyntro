package com.zyntro.api.delivery.controller;

import com.zyntro.api.common.api.ApiResponse;
import com.zyntro.api.delivery.dto.DeliveryDtos.DeliveryEstimateDto;
import com.zyntro.api.delivery.dto.DeliveryDtos.DeliveryZonesResponseDto;
import com.zyntro.api.delivery.dto.DeliveryDtos.NearestZoneDto;
import com.zyntro.api.delivery.dto.DeliveryDtos.PickupStoresResponseDto;
import com.zyntro.api.delivery.service.DeliveryEstimatorService;
import com.zyntro.api.delivery.service.DeliveryEstimatorService.CachedBranch;
import lombok.RequiredArgsConstructor;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/delivery")
@RequiredArgsConstructor
public class DeliveryController {

    private final DeliveryEstimatorService deliveryEstimatorService;

    @GetMapping("/branches")
    public ApiResponse<List<CachedBranch>> listBranches(
            @RequestParam(defaultValue = "en") String locale
    ) {
        return ApiResponse.ok(deliveryEstimatorService.listActiveBranches(locale));
    }

    @GetMapping("/zones")
    public ApiResponse<DeliveryZonesResponseDto> getZones(
            @RequestParam(defaultValue = "en") String locale
    ) {
        return ApiResponse.ok(deliveryEstimatorService.getZonesTree(locale));
    }

    @GetMapping("/zones/nearest")
    public ApiResponse<NearestZoneDto> findNearestZone(
            @RequestParam double lat,
            @RequestParam double lng,
            @RequestParam(defaultValue = "en") String locale
    ) {
        return ApiResponse.ok(deliveryEstimatorService.findNearestZone(lat, lng, locale));
    }

    @GetMapping("/estimate")
    public ApiResponse<DeliveryEstimateDto> estimateDelivery(
            @RequestParam UUID zoneId,
            @RequestParam String productSlug,
            @RequestParam(required = false) String sku,
            @RequestParam(defaultValue = "1") int quantity,
            @RequestParam(defaultValue = "en") String locale
    ) {
        return ApiResponse.ok(deliveryEstimatorService.estimateDelivery(zoneId, productSlug, sku, quantity, locale));
    }

    @GetMapping("/pickup-stores")
    public ApiResponse<PickupStoresResponseDto> listPickupStores(
            @RequestParam String productSlug,
            @RequestParam(required = false) String sku,
            @RequestParam(required = false) String governorateCode,
            @RequestParam(required = false) Double lat,
            @RequestParam(required = false) Double lng,
            @RequestParam(defaultValue = "en") String locale
    ) {
        return ApiResponse.ok(deliveryEstimatorService.listPickupStores(
                productSlug,
                sku,
                governorateCode,
                lat,
                lng,
                locale
        ));
    }
}
