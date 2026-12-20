package com.zyntro.api.admin.dto;

import java.time.Instant;
import java.util.List;
import java.util.Map;

public record AdminSystemHealthDto(
        String overallStatus,
        String version,
        List<String> activeProfiles,
        long uptimeSeconds,
        long jvmHeapUsedBytes,
        long jvmHeapMaxBytes,
        Map<String, ComponentHealthDto> components,
        Instant checkedAt
) {
    public record ComponentHealthDto(String status, long latencyMs) {
    }
}
