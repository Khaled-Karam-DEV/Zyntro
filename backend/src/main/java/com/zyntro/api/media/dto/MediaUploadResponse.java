package com.zyntro.api.media.dto;

public record MediaUploadResponse(
        String objectKey,
        String publicUrl,
        String contentType,
        long fileSizeBytes,
        int width,
        int height,
        boolean exifStripped
) {
}
