package com.zyntro.api.media.dto;

import java.time.Instant;
import java.util.Map;

public record PresignUploadResponse(
        String objectKey,
        String uploadUrl,
        String publicUrl,
        String contentType,
        long fileSizeBytes,
        Instant expiresAt,
        Map<String, String> requiredHeaders
) {
}
