package com.zyntro.api.verification.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SendOtpRequest(
        @NotBlank(message = "Phone number is required")
        @Size(max = 32)
        String phone
) {
}
