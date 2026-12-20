package com.zyntro.api.auth.security;

import com.zyntro.api.auth.config.JwtProperties;
import com.zyntro.api.auth.domain.Role;
import com.zyntro.api.common.exception.AppException;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import io.jsonwebtoken.security.SignatureException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

@Service
public class JjwtService implements JwtService {

    private static final String CLAIM_ROLE = "role";
    private static final String CLAIM_IAT_MS = "iat_ms";

    private final SecretKey signingKey;
    private final SecretKey previousSigningKey;
    private final JwtProperties jwtProperties;

    public JjwtService(JwtProperties jwtProperties) {
        this.jwtProperties = jwtProperties;
        byte[] keyBytes = jwtProperties.secret().getBytes(StandardCharsets.UTF_8);
        this.signingKey = Keys.hmacShaKeyFor(keyBytes);
        String prev = jwtProperties.previousSecret();
        this.previousSigningKey = (prev != null && !prev.isBlank())
                ? Keys.hmacShaKeyFor(prev.getBytes(StandardCharsets.UTF_8))
                : null;
    }

    @Override
    public GeneratedToken generateAccessToken(UUID userId, Role role) {
        Instant now = Instant.now();
        Instant expiresAt = now.plusMillis(jwtProperties.accessTokenExpirationMs());
        String jti = UUID.randomUUID().toString();

        String token = Jwts.builder()
                .id(jti)
                .subject(userId.toString())
                .claim(CLAIM_ROLE, role.name())
                .claim(CLAIM_IAT_MS, now.toEpochMilli())
                .issuedAt(Date.from(now))
                .expiration(Date.from(expiresAt))
                .signWith(signingKey)
                .compact();

        return new GeneratedToken(token, jti, expiresAt);
    }

    @Override
    public ZyntroPrincipal parseAccessToken(String token) {
        try {
            Claims claims = parseClaimsWithFallback(token);

            UUID userId = UUID.fromString(claims.getSubject());
            Role role = Role.valueOf(claims.get(CLAIM_ROLE, String.class));
            String jti = claims.getId();
            Instant expiresAt = claims.getExpiration().toInstant();
            Number iatMs = claims.get(CLAIM_IAT_MS, Number.class);
            Instant issuedAt = iatMs != null
                    ? Instant.ofEpochMilli(iatMs.longValue())
                    : (claims.getIssuedAt() != null ? claims.getIssuedAt().toInstant() : Instant.EPOCH);

            if (jti == null || jti.isBlank()) {
                throw new AppException("INVALID_TOKEN", "Token missing identifier.", HttpStatus.UNAUTHORIZED);
            }

            return new ZyntroPrincipal(userId, role, jti, expiresAt, issuedAt);
        } catch (AppException ex) {
            throw ex;
        } catch (JwtException | IllegalArgumentException ex) {
            throw new AppException("INVALID_TOKEN", "Invalid or expired access token.", HttpStatus.UNAUTHORIZED);
        }
    }

    private Claims parseClaimsWithFallback(String token) {
        try {
            return Jwts.parser()
                    .verifyWith(signingKey)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
        } catch (SignatureException ex) {
            if (previousSigningKey == null) {
                throw ex;
            }
            return Jwts.parser()
                    .verifyWith(previousSigningKey)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
        }
    }
}
