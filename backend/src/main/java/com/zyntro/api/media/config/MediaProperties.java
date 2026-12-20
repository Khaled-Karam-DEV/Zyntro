package com.zyntro.api.media.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.ConstructorBinding;

import java.util.List;

@ConfigurationProperties(prefix = "zyntro.media")
public record MediaProperties(
        String endpoint,
        String publicBaseUrl,
        String region,
        String bucket,
        String accessKey,
        String secretKey,
        long presignTtlSeconds,
        long maxFileSizeBytes,
        long orphanTtlHours,
        List<String> allowedContentTypes,
        List<String> corsAllowedOrigins,
        boolean bootstrapEnabled,
        boolean orphanCleanupEnabled,
        long orphanCleanupIntervalMs,
        Boolean includeBucketInPublicUrl
) {
    @ConstructorBinding
    public MediaProperties {
        if (endpoint == null || endpoint.isBlank()) {
            endpoint = "http://localhost:9000";
        }
        if (publicBaseUrl == null || publicBaseUrl.isBlank()) {
            publicBaseUrl = endpoint;
        }
        if (region == null || region.isBlank()) {
            region = "us-east-1";
        }
        if (bucket == null || bucket.isBlank()) {
            bucket = "zyntro-media";
        }
        if (presignTtlSeconds <= 0) {
            presignTtlSeconds = 300;
        }
        if (maxFileSizeBytes <= 0) {
            maxFileSizeBytes = 5_242_880L;
        }
        if (orphanTtlHours <= 0) {
            orphanTtlHours = 24;
        }
        if (allowedContentTypes == null || allowedContentTypes.isEmpty()) {
            allowedContentTypes = List.of("image/jpeg", "image/png", "image/webp", "image/avif");
        }
        if (corsAllowedOrigins == null || corsAllowedOrigins.isEmpty()) {
            corsAllowedOrigins = List.of("http://localhost:3000", "http://localhost:3001");
        }
        if (orphanCleanupIntervalMs <= 0) {
            orphanCleanupIntervalMs = 3_600_000L;
        }
        if (includeBucketInPublicUrl == null) {
            includeBucketInPublicUrl = Boolean.TRUE;
        }
    }

    public MediaProperties(
            String endpoint,
            String publicBaseUrl,
            String region,
            String bucket,
            String accessKey,
            String secretKey,
            long presignTtlSeconds,
            long maxFileSizeBytes,
            long orphanTtlHours,
            List<String> allowedContentTypes,
            List<String> corsAllowedOrigins,
            boolean bootstrapEnabled,
            boolean orphanCleanupEnabled,
            long orphanCleanupIntervalMs
    ) {
        this(
                endpoint,
                publicBaseUrl,
                region,
                bucket,
                accessKey,
                secretKey,
                presignTtlSeconds,
                maxFileSizeBytes,
                orphanTtlHours,
                allowedContentTypes,
                corsAllowedOrigins,
                bootstrapEnabled,
                orphanCleanupEnabled,
                orphanCleanupIntervalMs,
                Boolean.TRUE
        );
    }
}
