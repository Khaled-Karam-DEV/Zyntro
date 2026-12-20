package com.zyntro.api.auth.dto;

public record OAuthProvidersDto(
        boolean googleEnabled,
        boolean appleEnabled,
        String googleClientId,
        String appleServiceId
) {
}
