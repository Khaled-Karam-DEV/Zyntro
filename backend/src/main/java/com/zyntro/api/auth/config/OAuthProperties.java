package com.zyntro.api.auth.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.ConstructorBinding;

import java.util.List;

@ConfigurationProperties(prefix = "zyntro.security.oauth")
public record OAuthProperties(
        ProviderConfig google,
        ProviderConfig apple,
        long jwksCacheSeconds
) {
    private static final String DEFAULT_GOOGLE_JWKS = "https://www.googleapis.com/oauth2/v3/certs";
    private static final String DEFAULT_APPLE_JWKS = "https://appleid.apple.com/auth/keys";

    @ConstructorBinding
    public OAuthProperties {
        google = google == null ? new ProviderConfig(false, List.of(), DEFAULT_GOOGLE_JWKS) : google.withDefaultJwks(DEFAULT_GOOGLE_JWKS);
        apple = apple == null ? new ProviderConfig(false, List.of(), DEFAULT_APPLE_JWKS) : apple.withDefaultJwks(DEFAULT_APPLE_JWKS);
        if (jwksCacheSeconds <= 0) {
            jwksCacheSeconds = 3600;
        }
        jwksCacheSeconds = Math.max(60, Math.min(86400, jwksCacheSeconds));
    }

    public record ProviderConfig(
            boolean enabled,
            List<String> clientIds,
            String jwksUri
    ) {
        public ProviderConfig {
            clientIds = clientIds == null ? List.of() : clientIds;
            jwksUri = jwksUri == null ? "" : jwksUri.trim();
        }

        public ProviderConfig withDefaultJwks(String defaultJwksUri) {
            return new ProviderConfig(enabled, clientIds, jwksUri.isBlank() ? defaultJwksUri : jwksUri);
        }

        public List<String> normalizedClientIds() {
            return clientIds.stream()
                    .filter(id -> id != null && !id.isBlank())
                    .map(String::trim)
                    .distinct()
                    .toList();
        }

        public boolean isConfigured() {
            return enabled && !normalizedClientIds().isEmpty();
        }

        public String primaryClientId() {
            List<String> ids = normalizedClientIds();
            return (enabled && !ids.isEmpty()) ? ids.get(0) : null;
        }
    }
}
