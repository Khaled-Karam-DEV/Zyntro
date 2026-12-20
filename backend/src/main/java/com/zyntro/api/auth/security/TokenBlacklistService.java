package com.zyntro.api.auth.security;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

public interface TokenBlacklistService {

    void blacklist(String jti, Duration ttl);

    boolean isBlacklisted(String jti);

    void revokeAllUserTokensBefore(UUID userId, Instant cutoff, Duration ttl);

    default void revokeAllForUser(UUID userId) {
        revokeAllUserTokensBefore(userId, Instant.now(), Duration.ofMinutes(15));
    }

    default void revokeAllForUser(UUID userId, Duration ttl) {
        revokeAllUserTokensBefore(userId, Instant.now(), ttl);
    }

    boolean isRevokedForUser(UUID userId, Instant issuedAt);

    static void blacklistPrincipal(TokenBlacklistService service, ZyntroPrincipal principal, Instant now) {
        if (principal != null && principal.jti() != null && principal.expiresAt() != null) {
            Duration remainingTtl = Duration.between(now, principal.expiresAt());
            if (!remainingTtl.isNegative() && !remainingTtl.isZero()) {
                service.blacklist(principal.jti(), remainingTtl);
            }
        }
    }
}
