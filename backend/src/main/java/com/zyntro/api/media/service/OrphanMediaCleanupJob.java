package com.zyntro.api.media.service;

import com.zyntro.api.media.config.MediaProperties;
import com.zyntro.api.media.dto.StoredMediaObject;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;

/** Deletes unattached admin-uploaded product images older than orphanTtlHours (default 24h). */
@Slf4j
@Component
@RequiredArgsConstructor
public class OrphanMediaCleanupJob {

    static final String UPLOAD_PREFIX = "products/uploads/";

    private final MediaStorageService mediaStorageService;
    private final ReferencedMediaKeyProvider referencedMediaKeyProvider;
    private final MediaProperties props;

    @Scheduled(fixedDelayString = "${zyntro.media.orphan-cleanup-interval-ms:3600000}", initialDelay = 60000)
    public int cleanupExpiredOrphans() {
        if (!props.orphanCleanupEnabled()) {
            return 0;
        }
        Set<String> referencedKeys;
        List<StoredMediaObject> uploadedObjects;
        try {
            referencedKeys = referencedMediaKeyProvider.findAllReferencedMediaKeys();
            uploadedObjects = mediaStorageService.listObjects(UPLOAD_PREFIX);
        } catch (RuntimeException ex) {
            log.warn("Orphan media cleanup skipped: {}", ex.getMessage());
            return 0;
        }

        Instant cutoff = Instant.now().minus(props.orphanTtlHours(), ChronoUnit.HOURS);
        int deleted = 0;
        for (StoredMediaObject item : uploadedObjects) {
            if (item.lastModified() != null
                    && item.lastModified().isBefore(cutoff)
                    && !referencedKeys.contains(item.objectKey())) {
                mediaStorageService.deleteObjectQuietly(item.objectKey());
                deleted++;
            }
        }
        if (deleted > 0) {
            log.info("Removed {} expired unattached media object(s) from '{}'.", deleted, UPLOAD_PREFIX);
        }
        return deleted;
    }
}
