package com.zyntro.api.auth.dto;

import com.zyntro.api.auth.domain.OAuthProvider;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record OAuthExchangeRequest(
        @NotNull(message = "OAuth provider is required.")
        OAuthProvider provider,

        @NotBlank(message = "Identity token is required.")
        @Size(max = 8192, message = "Identity token exceeds maximum length.")
        String idToken,

        @Size(max = 256, message = "Nonce exceeds maximum length.")
        String nonce,

        @Size(max = 150, message = "Full name exceeds maximum length.")
        String fullName
) {
}
