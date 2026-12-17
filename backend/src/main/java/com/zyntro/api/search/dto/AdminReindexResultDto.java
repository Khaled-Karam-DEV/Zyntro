package com.zyntro.api.search.dto;

import java.time.Instant;

public record AdminReindexResultDto(
        String collectionName,
        long indexedDocuments,
        long failedDocuments,
        int synonymsSeeded,
        long durationMs,
        Instant completedAt
) {
}
