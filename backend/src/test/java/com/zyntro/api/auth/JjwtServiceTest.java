package com.zyntro.api.auth;

import com.zyntro.api.auth.config.JwtProperties;
import com.zyntro.api.auth.domain.Role;
import com.zyntro.api.auth.security.JjwtService;
import com.zyntro.api.auth.security.JwtService;
import com.zyntro.api.auth.security.ZyntroPrincipal;
import com.zyntro.api.common.exception.AppException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JjwtServiceTest {

    private static final String TEST_SECRET = "zyntro-unit-test-secret-key-must-be-at-least-256-bits-long-12345";

    private JjwtService serviceWithExpiration(long accessMs) {
        return new JjwtService(new JwtProperties(TEST_SECRET, accessMs, 2592000000L, 10, false));
    }

    @Test
    void generateAndParseAccessTokenRoundTrip() {
        JjwtService jwtService = serviceWithExpiration(900_000L);
        UUID userId = UUID.randomUUID();

        JwtService.GeneratedToken generated = jwtService.generateAccessToken(userId, Role.CUSTOMER);
        ZyntroPrincipal principal = jwtService.parseAccessToken(generated.token());

        assertThat(principal.userId()).isEqualTo(userId);
        assertThat(principal.role()).isEqualTo(Role.CUSTOMER);
        assertThat(principal.jti()).isEqualTo(generated.jti()).isNotBlank();
        assertThat(principal.expiresAt()).isAfter(Instant.now());
    }

    @Test
    void parseTamperedTokenThrowsUnauthorized() {
        JjwtService jwtService = serviceWithExpiration(900_000L);
        String token = jwtService.generateAccessToken(UUID.randomUUID(), Role.SUPER_ADMIN).token();
        String tampered = token.substring(0, token.length() - 4) + "XXXX";

        assertThatThrownBy(() -> jwtService.parseAccessToken(tampered))
                .isInstanceOf(AppException.class)
                .extracting("errorCode", "status")
                .containsExactly("INVALID_TOKEN", HttpStatus.UNAUTHORIZED);
    }

    @Test
    void parseExpiredTokenThrowsUnauthorized() {
        JjwtService expiredService = serviceWithExpiration(-1_000L);
        String token = expiredService.generateAccessToken(UUID.randomUUID(), Role.CUSTOMER).token();

        assertThatThrownBy(() -> expiredService.parseAccessToken(token))
                .isInstanceOf(AppException.class)
                .extracting("errorCode", "status")
                .containsExactly("INVALID_TOKEN", HttpStatus.UNAUTHORIZED);
    }

    @Test
    void dualKeyRotationAcceptsPreviousSecretAndSignsWithPrimary() {
        String oldSecret = "zyntro-old-secret-key-must-also-be-at-least-256-bits-long-99999";
        String unknownSecret = "zyntro-unknown-secret-key-must-be-at-least-256-bits-long-00000";

        JjwtService oldService = new JjwtService(new JwtProperties(oldSecret, 900_000L, 2592000000L, 10, false));
        UUID userId = UUID.randomUUID();
        String oldToken = oldService.generateAccessToken(userId, Role.CATALOG_MANAGER).token();

        JjwtService rotatedService = new JjwtService(new JwtProperties(TEST_SECRET, 900_000L, 2592000000L, 10, false, oldSecret));
        ZyntroPrincipal parsedOld = rotatedService.parseAccessToken(oldToken);
        assertThat(parsedOld.userId()).isEqualTo(userId);
        assertThat(parsedOld.role()).isEqualTo(Role.CATALOG_MANAGER);

        // New tokens are signed with the primary TEST_SECRET (verifiable without previousSecret).
        String newToken = rotatedService.generateAccessToken(userId, Role.SUPER_ADMIN).token();
        JjwtService primaryOnlyService = serviceWithExpiration(900_000L);
        assertThat(primaryOnlyService.parseAccessToken(newToken).role()).isEqualTo(Role.SUPER_ADMIN);

        // Tokens from an unrelated secret still fail closed.
        JjwtService unknownService = new JjwtService(new JwtProperties(unknownSecret, 900_000L, 2592000000L, 10, false));
        String badToken = unknownService.generateAccessToken(userId, Role.CUSTOMER).token();
        assertThatThrownBy(() -> rotatedService.parseAccessToken(badToken))
                .isInstanceOf(AppException.class)
                .extracting("errorCode", "status")
                .containsExactly("INVALID_TOKEN", HttpStatus.UNAUTHORIZED);
    }
}
