package com.zyntro.api.delivery.controller;

import com.zyntro.api.auth.config.CorsProperties;
import com.zyntro.api.auth.config.JwtProperties;
import com.zyntro.api.auth.config.SecurityConfig;
import com.zyntro.api.auth.security.JwtAuthenticationFilter;
import com.zyntro.api.auth.security.JwtService;
import com.zyntro.api.auth.security.TokenBlacklistService;
import com.zyntro.api.common.exception.AppException;
import com.zyntro.api.common.exception.GlobalExceptionHandler;
import com.zyntro.api.delivery.domain.PickupStatus;
import com.zyntro.api.delivery.dto.DeliveryDtos.DeliveryEstimateDto;
import com.zyntro.api.delivery.dto.DeliveryDtos.DeliveryZoneDto;
import com.zyntro.api.delivery.dto.DeliveryDtos.DeliveryZonesResponseDto;
import com.zyntro.api.delivery.dto.DeliveryDtos.GovernorateWithZonesDto;
import com.zyntro.api.delivery.dto.DeliveryDtos.NearestZoneDto;
import com.zyntro.api.delivery.dto.DeliveryDtos.PickupStoreDto;
import com.zyntro.api.delivery.dto.DeliveryDtos.PickupStoresResponseDto;
import com.zyntro.api.delivery.dto.DeliveryDtos.ReturnPolicyDto;
import com.zyntro.api.delivery.service.DeliveryEstimatorService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = DeliveryController.class)
@Import({SecurityConfig.class, GlobalExceptionHandler.class, JwtAuthenticationFilter.class})
@EnableConfigurationProperties({CorsProperties.class, JwtProperties.class})
@TestPropertySource(properties = {
        "JWT_SECRET=zyntro-unit-test-secret-key-must-be-at-least-256-bits-long-12345",
        "POSTGRES_PASSWORD=test",
        "MONGO_PASSWORD=test",
        "REDIS_PASSWORD=test",
        "ZYNTRO_SMS_PROVIDER=mock"
})
class DeliveryControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private DeliveryEstimatorService deliveryEstimatorService;
    @MockitoBean
    private JwtService jwtService;
    @MockitoBean
    private TokenBlacklistService tokenBlacklistService;

    private final UUID govId = UUID.fromString("11000000-0000-4000-8000-000000000001");
    private final UUID zoneId = UUID.fromString("22000000-0000-4000-8000-000000000001");

    private DeliveryZoneDto sampleZone() {
        return new DeliveryZoneDto(
                zoneId, govId, "cairo", "Cairo", "cairo-nasr-city", "Nasr City",
                new BigDecimal("49.00"), new BigDecimal("200.00"), new BigDecimal("2500.00"),
                1, 2, 1, true, true, true,
                new BigDecimal("30.0511000"), new BigDecimal("31.3656000")
        );
    }

    @Test
    void getZonesIsPublicAndReturnsHierarchy() throws Exception {
        DeliveryZonesResponseDto dto = new DeliveryZonesResponseDto(
                zoneId,
                "cairo",
                List.of(new GovernorateWithZonesDto(govId, "cairo", "Cairo", "GREATER_CAIRO", List.of(sampleZone())))
        );
        when(deliveryEstimatorService.getZonesTree("en")).thenReturn(dto);

        mockMvc.perform(get("/api/v1/delivery/zones").param("locale", "en"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.defaultGovernorateCode").value("cairo"))
                .andExpect(jsonPath("$.data.governorates[0].zones[0].code").value("cairo-nasr-city"));
    }

    @Test
    void findNearestZoneReturnsMatchAndPropagatesValidationError() throws Exception {
        when(deliveryEstimatorService.findNearestZone(30.05, 31.36, "en"))
                .thenReturn(new NearestZoneDto(true, 0.54, sampleZone()));

        mockMvc.perform(get("/api/v1/delivery/zones/nearest")
                        .param("lat", "30.05")
                        .param("lng", "31.36"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.inServiceArea").value(true))
                .andExpect(jsonPath("$.data.zone.code").value("cairo-nasr-city"));

        when(deliveryEstimatorService.findNearestZone(200, 31, "en"))
                .thenThrow(new AppException("INVALID_COORDINATES", "Invalid coords.", HttpStatus.BAD_REQUEST));

        mockMvc.perform(get("/api/v1/delivery/zones/nearest")
                        .param("lat", "200")
                        .param("lng", "31"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("INVALID_COORDINATES"));
    }

    @Test
    void estimateReturnsPayloadAndRejectsMalformedUuid() throws Exception {
        DeliveryEstimateDto estimate = new DeliveryEstimateDto(
                sampleZone(), "iphone-16", "IP16-128", 1, new BigDecimal("48000.00"),
                true, false, true, null, new BigDecimal("0.00"), new BigDecimal("49.00"),
                new BigDecimal("0.00"), true, new BigDecimal("2500.00"), new BigDecimal("0.00"),
                true, LocalDate.of(2026, 12, 22), LocalDate.of(2026, 12, 23),
                "Tue, Dec 22 – Wed, Dec 23", "16:00", true, null,
                new ReturnPolicyDto(14, 30, "14-day returns", "Summary", null, List.of())
        );
        when(deliveryEstimatorService.estimateDelivery(zoneId, "iphone-16", "IP16-128", 1, "en"))
                .thenReturn(estimate);

        mockMvc.perform(get("/api/v1/delivery/estimate")
                        .param("zoneId", zoneId.toString())
                        .param("productSlug", "iphone-16")
                        .param("sku", "IP16-128")
                        .param("quantity", "1")
                        .param("locale", "en"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.freeShipping").value(true))
                .andExpect(jsonPath("$.data.estimatedWindowText").value("Tue, Dec 22 – Wed, Dec 23"));

        mockMvc.perform(get("/api/v1/delivery/estimate")
                        .param("zoneId", "not-a-uuid")
                        .param("productSlug", "iphone-16"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("BAD_REQUEST"));
    }

    @Test
    void listPickupStoresIsPublicAndReturnsReadiness() throws Exception {
        PickupStoreDto store = new PickupStoreDto(
                UUID.randomUUID(), "cairo-citystars", "Zyntro Citystars Mall", "cairo", "Cairo",
                zoneId, "Nasr City", "+20224802101", "Daily 10-11",
                new BigDecimal("30.0729000"), new BigDecimal("31.3456000"), 2.4,
                PickupStatus.READY_IN_2_HOURS, "Ready in 2 hours", new BigDecimal("0.00"), true
        );
        when(deliveryEstimatorService.listPickupStores("iphone-16", null, "cairo", null, null, "en"))
                .thenReturn(new PickupStoresResponseDto("iphone-16", "IP16-128", false, 1, 1, List.of(store)));

        mockMvc.perform(get("/api/v1/delivery/pickup-stores")
                        .param("productSlug", "iphone-16")
                        .param("governorateCode", "cairo"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.readyStoreCount").value(1))
                .andExpect(jsonPath("$.data.stores[0].pickupStatus").value("READY_IN_2_HOURS"));
    }
}
