package com.zyntro.api.media.service;

import com.zyntro.api.media.config.MediaProperties;
import com.zyntro.api.media.dto.StoredMediaObject;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

/** Deletes unattached admin-uploaded product images older than orphanTtlHours (default 24h). */
@Slf4j
@Component
public class OrphanMediaCleanupJob {

    static final String UPLOAD_PREFIX = "products/uploads/";
    static final String LOCK_KEY = "zyntro:lock:orphan-media-cleanup";
    private static final Duration LOCK_TTL = Duration.ofMinutes(5);
    private static final DefaultRedisScript<Long> RELEASE_LOCK_SCRIPT = new DefaultRedisScript<>(
            "if redis.call('GET', KEYS[1]) == ARGV[1] then return redis.call('DEL', KEYS[1]) else return 0 end",
            Long.class
    );

    private final MediaStorageService mediaStorageService;
    private final ReferencedMediaKeyProvider referencedMediaKeyProvider;
    private final MediaProperties props;
    private final StringRedisTemplate redisTemplate;

    public OrphanMediaCleanupJob(
            MediaStorageService mediaStorageService,
            ReferencedMediaKeyProvider referencedMediaKeyProvider,
            MediaProperties props
    ) {
        this(mediaStorageService, referencedMediaKeyProvider, props, null);
    }

    @Autowired
    public OrphanMediaCleanupJob(
            MediaStorageService mediaStorageService,
            ReferencedMediaKeyProvider referencedMediaKeyProvider,
            MediaProperties props,
            @Autowired(required = false) StringRedisTemplate redisTemplate
    ) {
        this.mediaStorageService = mediaStorageService;
        this.referencedMediaKeyProvider = referencedMediaKeyProvider;
        this.props = props;
        this.redisTemplate = redisTemplate;
    }

    @Scheduled(fixedDelayString = "${zyntro.media.orphan-cleanup-interval-ms:3600000}", initialDelay = 60000)
    public int cleanupExpiredOrphans() {
        if (!props.orphanCleanupEnabled()) {
            return 0;
        }
        String lockToken = tryAcquireLock();
        if (redisTemplate != null && lockToken == null) {
            return 0;
        }

        Instant cutoff = Instant.now().minus(props.orphanTtlHours(), ChronoUnit.HOURS);
        AtomicInteger deleted = new AtomicInteger(0);
        try {
            mediaStorageService.forEachObjectPage(UPLOAD_PREFIX, page -> {
                Set<String> expiredKeys = new LinkedHashSet<>();
                for (StoredMediaObject item : page) {
                    if (item.lastModified() != null && item.lastModified().isBefore(cutoff)) {
                        expiredKeys.add(item.objectKey());
                    }
                }
                if (expiredKeys.isEmpty()) {
                    return;
                }
                Set<String> referenced = referencedMediaKeyProvider.findReferencedMediaKeysIn(expiredKeys);
                for (String key : expiredKeys) {
                    if (!referenced.contains(key)) {
                        mediaStorageService.deleteObjectQuietly(key);
                        deleted.incrementAndGet();
                    }
                }
            });
        } catch (RuntimeException ex) {
            log.warn("Orphan media cleanup skipped: {}", ex.getMessage());
            return 0;
        } finally {
            releaseLock(lockToken);
        }

        if (deleted.get() > 0) {
            log.info("Removed {} expired unattached media object(s) from '{}'.", deleted.get(), UPLOAD_PREFIX);
        }
        return deleted.get();
    }

    private String tryAcquireLock() {
        if (redisTemplate == null) {
            return null;
        }
        String token = UUID.randomUUID().toString();
        try {
            Boolean acquired = redisTemplate.opsForValue().setIfAbsent(LOCK_KEY, token, LOCK_TTL);
            return Boolean.TRUE.equals(acquired) ? token : null;
        } catch (RuntimeException ex) {
            log.warn("Redis lock unavailable for orphan cleanup, running locally: {}", ex.getMessage());
            return "fallback-no-redis";
        }
    }

    private void releaseLock(String lockToken) {
        if (redisTemplate == null || lockToken == null || "fallback-no-redis".equals(lockToken)) {
            return;
        }
        try {
            redisTemplate.execute(RELEASE_LOCK_SCRIPT, List.of(LOCK_KEY), lockToken);
        } catch (RuntimeException ex) {
            log.warn("Failed to release orphan cleanup lock: {}", ex.getMessage());
        }
    }
}
