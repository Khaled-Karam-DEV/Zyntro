package com.zyntro.api.auth.security;

import com.zyntro.api.auth.domain.Role;

import java.time.Instant;
import java.util.UUID;

public record ZyntroPrincipal(
        UUID userId,
        Role role,
        String jti,
        Instant expiresAt
) {
}
