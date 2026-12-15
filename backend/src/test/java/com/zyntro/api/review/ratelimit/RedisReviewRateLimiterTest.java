package com.zyntro.api.review.ratelimit;

import com.zyntro.api.common.exception.AppException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RedisReviewRateLimiterTest {

    @Mock
    private StringRedisTemplate redisTemplate;

    private RedisReviewRateLimiter rateLimiter;

    @BeforeEach
    void setUp() {
        rateLimiter = new RedisReviewRateLimiter(redisTemplate);
    }

    @Test
    @SuppressWarnings("unchecked")
    void enforcesWindowWithAtomicScriptAndFailsOpenWhenRedisThrows() {
        UUID userId = UUID.randomUUID();
        List<String> keys = List.of("zyntro:rl:review:" + userId);

        when(redisTemplate.execute(any(RedisScript.class), eq(keys), eq("900"))).thenReturn(1L);
        assertDoesNotThrow(() -> rateLimiter.checkAndConsume(userId));

        when(redisTemplate.execute(any(RedisScript.class), eq(keys), eq("900"))).thenReturn(11L);
        assertEquals("REVIEW_RATE_LIMITED", assertThrows(
                AppException.class,
                () -> rateLimiter.checkAndConsume(userId)
        ).getErrorCode());

        when(redisTemplate.execute(any(RedisScript.class), eq(keys), eq("900")))
                .thenThrow(new RuntimeException("Redis down"));
        assertDoesNotThrow(() -> rateLimiter.checkAndConsume(userId));
    }
}
