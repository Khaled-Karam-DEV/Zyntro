package com.zyntro.api.auth.security;

import java.time.Instant;

public interface JwtService {

    GeneratedToken generateAccessToken(java.util.UUID userId, com.zyntro.api.auth.domain.Role role);

    ZyntroPrincipal parseAccessToken(String token);

    record GeneratedToken(String token, String jti, Instant expiresAt) {
    }
}
