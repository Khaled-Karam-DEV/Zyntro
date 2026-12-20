package com.zyntro.api.auth.security;

import com.zyntro.api.auth.domain.OAuthProvider;

public record VerifiedOAuthClaims(
        OAuthProvider provider,
        String subject,
        String email,
        boolean emailVerified,
        String fullName
) {
}
