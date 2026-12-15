package com.zyntro.api.media.dto;

import java.time.Instant;

public record StoredMediaObject(
        String objectKey,
        Instant lastModified,
        long sizeBytes
) {
}
