package com.zyntro.api.auth.security;

import com.zyntro.api.auth.config.OAuthProperties;
import com.zyntro.api.auth.domain.OAuthProvider;
import com.zyntro.api.common.exception.AppException;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jws;
import io.jsonwebtoken.JwsHeader;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.LocatorAdapter;
import io.jsonwebtoken.security.Jwk;
import io.jsonwebtoken.security.JwkSet;
import io.jsonwebtoken.security.Jwks;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.Key;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.interfaces.RSAPublicKey;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

@Slf4j
@Service
public class JwksOAuthIdTokenVerifier implements OAuthIdTokenVerifier {

    private static final Set<String> ALLOWED_ALGORITHMS = Set.of("RS256", "RS384", "RS512");
    private static final Set<String> GOOGLE_ISSUERS = Set.of("accounts.google.com", "https://accounts.google.com");
    private static final Set<String> APPLE_ISSUERS = Set.of("https://appleid.apple.com");
    private static final Duration FORCE_REFRESH_COOLDOWN = Duration.ofSeconds(30);
    private static final int MAX_SUBJECT_LENGTH = 255;
    private static final int MAX_JWKS_BYTES = 256 * 1024;

    private final OAuthProperties oAuthProperties;
    private final Function<String, String> jwksFetcher;
    private final Map<String, CachedJwkSet> cache = new ConcurrentHashMap<>();
    private final Map<String, Object> refreshLocks = new ConcurrentHashMap<>();

    @Autowired
    public JwksOAuthIdTokenVerifier(OAuthProperties oAuthProperties) {
        this(oAuthProperties, defaultHttpFetcher());
    }

    public JwksOAuthIdTokenVerifier(OAuthProperties oAuthProperties, Function<String, String> jwksFetcher) {
        this.oAuthProperties = oAuthProperties;
        this.jwksFetcher = jwksFetcher;
    }

    @Override
    public VerifiedOAuthClaims verify(OAuthProvider provider, String idToken, String rawNonce) {
        OAuthProperties.ProviderConfig config = provider == OAuthProvider.GOOGLE
                ? oAuthProperties.google()
                : oAuthProperties.apple();

        if (!config.isConfigured()) {
            throw new AppException(
                    "OAUTH_PROVIDER_DISABLED",
                    provider.name() + " sign-in is not configured.",
                    HttpStatus.SERVICE_UNAVAILABLE
            );
        }

        if (idToken == null || idToken.isBlank()) {
            throw invalidToken();
        }

        try {
            Jws<Claims> jws = Jwts.parser()
                    .clockSkewSeconds(60)
                    .keyLocator(new JwksKeyLocator(config.jwksUri()))
                    .build()
                    .parseSignedClaims(idToken.trim());

            String algorithm = jws.getHeader().getAlgorithm();
            if (algorithm == null || !ALLOWED_ALGORITHMS.contains(algorithm)) {
                throw invalidToken();
            }

            Claims claims = jws.getPayload();
            validateIssuer(provider, claims.getIssuer());
            validateAudience(claims.getAudience(), config.normalizedClientIds());
            validateNonce(claims.get("nonce", String.class), rawNonce);

            String subject = claims.getSubject();
            if (subject == null || subject.isBlank() || subject.trim().length() > MAX_SUBJECT_LENGTH) {
                throw invalidToken();
            }

            String email = claims.get("email", String.class);
            boolean emailVerified = parseEmailVerified(claims.get("email_verified"));
            String fullName = claims.get("name", String.class);

            return new VerifiedOAuthClaims(
                    provider,
                    subject.trim(),
                    email == null ? null : email.trim(),
                    emailVerified,
                    fullName == null ? null : fullName.trim()
            );
        } catch (AppException ex) {
            throw ex;
        } catch (JwtException | IllegalArgumentException ex) {
            log.debug("OAuth token verification rejected for provider={}: {}", provider, ex.getMessage());
            throw invalidToken();
        }
    }

    private void validateIssuer(OAuthProvider provider, String issuer) {
        if (issuer == null || issuer.isBlank()) {
            throw invalidToken();
        }
        Set<String> allowed = provider == OAuthProvider.GOOGLE ? GOOGLE_ISSUERS : APPLE_ISSUERS;
        if (!allowed.contains(issuer.trim())) {
            throw invalidToken();
        }
    }

    private void validateAudience(Set<String> tokenAudiences, List<String> allowedClientIds) {
        if (tokenAudiences == null || tokenAudiences.isEmpty()) {
            throw invalidToken();
        }
        boolean matched = tokenAudiences.stream()
                .filter(aud -> aud != null && !aud.isBlank())
                .map(String::trim)
                .anyMatch(allowedClientIds::contains);
        if (!matched) {
            throw invalidToken();
        }
    }

    private void validateNonce(String tokenNonce, String rawNonce) {
        boolean hasTokenNonce = tokenNonce != null && !tokenNonce.isBlank();
        boolean hasRawNonce = rawNonce != null && !rawNonce.isBlank();
        if (!hasTokenNonce && !hasRawNonce) {
            return;
        }
        if (!hasTokenNonce || !hasRawNonce) {
            throw invalidToken();
        }
        String normalizedTokenNonce = tokenNonce.trim();
        String normalizedRawNonce = rawNonce.trim();
        byte[] tokenBytes = normalizedTokenNonce.getBytes(StandardCharsets.UTF_8);
        boolean matchesRaw = MessageDigest.isEqual(
                tokenBytes,
                normalizedRawNonce.getBytes(StandardCharsets.UTF_8)
        );
        boolean matchesSha256 = MessageDigest.isEqual(
                tokenBytes,
                sha256Hex(normalizedRawNonce).getBytes(StandardCharsets.UTF_8)
        );
        if (!matchesRaw && !matchesSha256) {
            throw invalidToken();
        }
    }

    private boolean parseEmailVerified(Object value) {
        if (value instanceof Boolean boolVal) {
            return boolVal;
        }
        if (value instanceof String strVal) {
            return "true".equalsIgnoreCase(strVal.trim());
        }
        return false;
    }

    private RSAPublicKey resolveRsaPublicKey(String jwksUri, String kid) {
        if (kid == null || kid.isBlank()) {
            throw invalidToken();
        }
        Instant now = Instant.now();
        CachedJwkSet entry = cache.get(jwksUri);
        if (entry == null || entry.isExpired(now)) {
            entry = refreshJwks(jwksUri, now);
        }
        RSAPublicKey key = findRsaKey(entry.jwkSet(), kid);
        if (key != null) {
            return key;
        }
        if (Duration.between(entry.fetchedAt(), now).compareTo(FORCE_REFRESH_COOLDOWN) >= 0) {
            entry = refreshJwks(jwksUri, now);
            key = findRsaKey(entry.jwkSet(), kid);
            if (key != null) {
                return key;
            }
        }
        throw invalidToken();
    }

    private CachedJwkSet refreshJwks(String jwksUri, Instant now) {
        Object lock = refreshLocks.computeIfAbsent(jwksUri, ignored -> new Object());
        synchronized (lock) {
            CachedJwkSet current = cache.get(jwksUri);
            if (current != null && !current.isExpired(now)
                    && Duration.between(current.fetchedAt(), now).compareTo(FORCE_REFRESH_COOLDOWN) < 0) {
                return current;
            }
            String body = jwksFetcher.apply(jwksUri);
            if (body == null || body.isBlank()) {
                throw invalidToken();
            }
            JwkSet jwkSet = Jwks.setParser().build().parse(body);
            Instant expiresAt = now.plusSeconds(oAuthProperties.jwksCacheSeconds());
            CachedJwkSet fresh = new CachedJwkSet(jwkSet, now, expiresAt);
            cache.put(jwksUri, fresh);
            return fresh;
        }
    }

    private RSAPublicKey findRsaKey(JwkSet jwkSet, String kid) {
        for (Jwk<?> jwk : jwkSet.getKeys()) {
            if (kid.equals(jwk.getId()) && jwk.toKey() instanceof RSAPublicKey rsaPublicKey) {
                return rsaPublicKey;
            }
        }
        return null;
    }

    private static String sha256Hex(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }

    private static AppException invalidToken() {
        return new AppException(
                "OAUTH_TOKEN_INVALID",
                "Invalid or expired social identity token.",
                HttpStatus.UNAUTHORIZED
        );
    }

    private static Function<String, String> defaultHttpFetcher() {
        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(3))
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
        return jwksUri -> {
            try {
                URI uri = URI.create(jwksUri);
                if (!"https".equalsIgnoreCase(uri.getScheme())) {
                    throw new IllegalArgumentException("JWKS URI must use HTTPS");
                }
                HttpRequest request = HttpRequest.newBuilder(uri)
                        .GET()
                        .timeout(Duration.ofSeconds(5))
                        .header("Accept", "application/json")
                        .build();
                HttpResponse<InputStream> response = client.send(request, HttpResponse.BodyHandlers.ofInputStream());
                try (InputStream stream = response.body()) {
                    if (response.statusCode() != 200) {
                        throw new IllegalArgumentException("JWKS endpoint returned HTTP " + response.statusCode());
                    }
                    ByteArrayOutputStream out = new ByteArrayOutputStream();
                    byte[] buffer = new byte[4096];
                    int read;
                    int total = 0;
                    while ((read = stream.read(buffer)) != -1) {
                        total += read;
                        if (total > MAX_JWKS_BYTES) {
                            throw new IllegalArgumentException("JWKS response exceeds maximum size");
                        }
                        out.write(buffer, 0, read);
                    }
                    return out.toString(StandardCharsets.UTF_8);
                }
            } catch (IOException ex) {
                throw new IllegalArgumentException("Failed to fetch JWKS", ex);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                throw new IllegalArgumentException("JWKS fetch interrupted", ex);
            }
        };
    }

    private final class JwksKeyLocator extends LocatorAdapter<Key> {
        private final String jwksUri;

        private JwksKeyLocator(String jwksUri) {
            this.jwksUri = jwksUri;
        }

        @Override
        protected Key locate(JwsHeader header) {
            String algorithm = header.getAlgorithm();
            if (algorithm == null || !ALLOWED_ALGORITHMS.contains(algorithm)) {
                throw invalidToken();
            }
            return resolveRsaPublicKey(jwksUri, header.getKeyId());
        }
    }

    private record CachedJwkSet(JwkSet jwkSet, Instant fetchedAt, Instant expiresAt) {
        boolean isExpired(Instant now) {
            return !now.isBefore(expiresAt);
        }
    }
}
