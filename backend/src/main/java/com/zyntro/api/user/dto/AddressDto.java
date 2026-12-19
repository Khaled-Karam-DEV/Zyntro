package com.zyntro.api.user.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.zyntro.api.user.domain.Address;

import java.math.BigDecimal;
import java.util.UUID;

public record AddressDto(
        UUID id,
        String label,
        String recipientName,
        String phone,
        String governorate,
        String governorateCode,
        UUID zoneId,
        String city,
        String area,
        String streetAddress,
        String buildingFloorApt,
        BigDecimal latitude,
        BigDecimal longitude,
        @JsonProperty("isDefault")
        boolean isDefault
) {
    public static AddressDto from(Address address) {
        return new AddressDto(
                address.getId(),
                address.getLabel(),
                address.getRecipientName(),
                address.getPhone(),
                address.getGovernorate(),
                address.getGovernorateCode(),
                address.getZoneId(),
                address.getCity(),
                address.getArea(),
                address.getStreetAddress(),
                address.getBuildingFloorApt(),
                address.getLatitude(),
                address.getLongitude(),
                address.isDefault()
        );
    }
}
