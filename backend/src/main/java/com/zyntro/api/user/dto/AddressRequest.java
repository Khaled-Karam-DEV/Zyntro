package com.zyntro.api.user.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.UUID;

public record AddressRequest(
        @NotBlank(message = "Label is required (e.g. Home, Work)")
        @Size(max = 50)
        String label,

        @NotBlank(message = "Recipient name is required")
        @Size(max = 150)
        String recipientName,

        @NotBlank(message = "Phone is required")
        @Size(max = 32)
        String phone,

        @NotBlank(message = "Governorate is required")
        @Size(max = 100)
        String governorate,

        @NotBlank(message = "City is required")
        @Size(max = 100)
        String city,

        @Size(max = 100)
        String area,

        @NotBlank(message = "Street address is required")
        @Size(max = 500)
        String streetAddress,

        @Size(max = 150)
        String buildingFloorApt,

        @DecimalMin("-90.0")
        @DecimalMax("90.0")
        BigDecimal latitude,

        @DecimalMin("-180.0")
        @DecimalMax("180.0")
        BigDecimal longitude,

        @JsonProperty("isDefault")
        boolean isDefault,

        UUID zoneId
) {
    public AddressRequest(
            String label,
            String recipientName,
            String phone,
            String governorate,
            String city,
            String area,
            String streetAddress,
            String buildingFloorApt,
            BigDecimal latitude,
            BigDecimal longitude,
            boolean isDefault
    ) {
        this(label, recipientName, phone, governorate, city, area, streetAddress,
                buildingFloorApt, latitude, longitude, isDefault, null);
    }
}
