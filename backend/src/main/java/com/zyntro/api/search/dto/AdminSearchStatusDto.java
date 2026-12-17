package com.zyntro.api.search.dto;

import java.time.Instant;

public record AdminSearchStatusDto(
        boolean enabled,
        boolean healthy,
        String aliasName,
        String activeCollection,
        long indexedDocuments,
        long mongoPublishedVisibleCount,
        boolean inSync,
        boolean reindexInProgress,
        Instant lastReindexedAt,
        Long lastReindexDurationMs,
        long synonymCount
) {
}
