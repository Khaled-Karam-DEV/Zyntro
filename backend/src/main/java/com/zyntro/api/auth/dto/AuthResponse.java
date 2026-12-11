package com.zyntro.api.auth.dto;

import java.time.Instant;

public record AuthResponse(
        String accessToken,
        String refreshToken,
        String tokenType,
        Instant accessTokenExpiresAt,
        UserSummaryDto user
) {
    public static AuthResponse bearer(
            String accessToken,
            String refreshToken,
            Instant accessTokenExpiresAt,
            UserSummaryDto user
    ) {
        return new AuthResponse(accessToken, refreshToken, "Bearer", accessTokenExpiresAt, user);
    }
}
