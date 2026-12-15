package com.zyntro.api.media.service;

import com.zyntro.api.media.config.MediaProperties;
import com.zyntro.api.media.dto.StoredMediaObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.data.redis.core.script.RedisScript;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrphanMediaCleanupJobTest {

    @Mock
    private MediaStorageService mediaStorageService;
    @Mock
    private ReferencedMediaKeyProvider referencedMediaKeyProvider;
    @Mock
    private StringRedisTemplate redisTemplate;
    @Mock
    private ValueOperations<String, String> valueOps;

    private MediaProperties props;

    @BeforeEach
    void setUp() {
        props = new MediaProperties(
                "http://localhost:9000",
                "http://localhost:9000",
                "us-east-1",
                "zyntro-media",
                "zyntro_minio",
                "secret",
                300,
                5_242_880L,
                24,
                List.of("image/png"),
                List.of("http://localhost:3000"),
                true,
                true,
                3_600_000L
        );
    }

    @Test
    @SuppressWarnings("unchecked")
    void skipsWhenDistributedLockHeldAndDeletesOnlyExpiredUnreferencedPageKeys() {
        OrphanMediaCleanupJob job = new OrphanMediaCleanupJob(
                mediaStorageService, referencedMediaKeyProvider, props, redisTemplate
        );
        when(redisTemplate.opsForValue()).thenReturn(valueOps);
        when(valueOps.setIfAbsent(eq(OrphanMediaCleanupJob.LOCK_KEY), anyString(), any(Duration.class)))
                .thenReturn(false);

        assertEquals(0, job.cleanupExpiredOrphans());
        verify(mediaStorageService, never()).forEachObjectPage(anyString(), any());

        when(valueOps.setIfAbsent(eq(OrphanMediaCleanupJob.LOCK_KEY), anyString(), any(Duration.class)))
                .thenReturn(true);

        Instant expired = Instant.now().minus(30, ChronoUnit.HOURS);
        Instant fresh = Instant.now().minus(1, ChronoUnit.HOURS);
        doAnswer(inv -> {
            Consumer<List<StoredMediaObject>> consumer = inv.getArgument(1);
            consumer.accept(List.of(
                    new StoredMediaObject("products/uploads/old-orphan.png", expired, 1200),
                    new StoredMediaObject("products/uploads/old-live.png", expired, 1200),
                    new StoredMediaObject("products/uploads/fresh-upload.png", fresh, 1200)
            ));
            return null;
        }).when(mediaStorageService).forEachObjectPage(eq(OrphanMediaCleanupJob.UPLOAD_PREFIX), any());

        when(referencedMediaKeyProvider.findReferencedMediaKeysIn(
                Set.of("products/uploads/old-orphan.png", "products/uploads/old-live.png")
        )).thenReturn(Set.of("products/uploads/old-live.png"));

        int deleted = job.cleanupExpiredOrphans();
        assertEquals(1, deleted);
        verify(mediaStorageService).deleteObjectQuietly("products/uploads/old-orphan.png");
        verify(mediaStorageService, never()).deleteObjectQuietly("products/uploads/old-live.png");
        verify(mediaStorageService, never()).deleteObjectQuietly("products/uploads/fresh-upload.png");
        verify(redisTemplate).execute(any(RedisScript.class), eq(List.of(OrphanMediaCleanupJob.LOCK_KEY)), anyString());
    }
}
