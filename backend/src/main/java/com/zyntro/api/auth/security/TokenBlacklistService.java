package com.zyntro.api.auth.security;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

public interface TokenBlacklistService {

    void blacklist(String jti, Duration ttl);

    boolean isBlacklisted(String jti);

    void revokeAllUserTokensBefore(UUID userId, Instant cutoff, Duration ttl);

    boolean isRevokedForUser(UUID userId, Instant issuedAt);
}
