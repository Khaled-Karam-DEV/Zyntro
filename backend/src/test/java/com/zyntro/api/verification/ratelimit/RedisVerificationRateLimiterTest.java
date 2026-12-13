package com.zyntro.api.verification.ratelimit;

import com.zyntro.api.common.exception.AppException;
import com.zyntro.api.verification.config.VerificationProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.http.HttpStatus;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RedisVerificationRateLimiterTest {

    @Mock
    private StringRedisTemplate redisTemplate;
    @Mock
    private ValueOperations<String, String> valueOps;

    private RedisVerificationRateLimiter rateLimiter;

    @BeforeEach
    void setUp() {
        VerificationProperties props = new VerificationProperties(
                true,
                new VerificationProperties.Otp(6, 300, 5),
                new VerificationProperties.Token(30),
                new VerificationProperties.RateLimit(60, 3, 15)
        );
        rateLimiter = new RedisVerificationRateLimiter(redisTemplate, props);
    }

    @Test
    void throwsCooldownWhenCooldownKeyPresent() {
        when(redisTemplate.hasKey("verification:rl:cooldown:sms:+201001234567")).thenReturn(true);
        when(redisTemplate.getExpire("verification:rl:cooldown:sms:+201001234567")).thenReturn(42L);

        assertThatThrownBy(() -> rateLimiter.checkAndConsume("sms", "+201001234567"))
                .isInstanceOf(AppException.class)
                .extracting("errorCode", "status")
                .containsExactly("RATE_LIMIT_COOLDOWN", HttpStatus.TOO_MANY_REQUESTS);
    }

    @Test
    void throwsRateLimitExceededWhenWindowMaxReached() {
        when(redisTemplate.hasKey("verification:rl:cooldown:sms:+201001234567")).thenReturn(false);
        when(redisTemplate.opsForValue()).thenReturn(valueOps);
        when(valueOps.get("verification:rl:window:sms:+201001234567")).thenReturn("3");

        assertThatThrownBy(() -> rateLimiter.checkAndConsume("sms", "+201001234567"))
                .isInstanceOf(AppException.class)
                .extracting("errorCode", "status")
                .containsExactly("RATE_LIMIT_EXCEEDED", HttpStatus.TOO_MANY_REQUESTS);
    }

    @Test
    void consumesCooldownAndSetsWindowTtlAtomicallyViaLua() {
        when(redisTemplate.hasKey("verification:rl:cooldown:email:user@zyntro.com")).thenReturn(false);
        when(redisTemplate.opsForValue()).thenReturn(valueOps);
        when(valueOps.get("verification:rl:window:email:user@zyntro.com")).thenReturn(null);
        when(redisTemplate.execute(
                any(RedisScript.class),
                eq(List.of("verification:rl:cooldown:email:user@zyntro.com", "verification:rl:window:email:user@zyntro.com")),
                eq("60"),
                eq("900")
        )).thenReturn(1L);

        rateLimiter.checkAndConsume("email", "user@zyntro.com");

        verify(redisTemplate).execute(
                any(RedisScript.class),
                eq(List.of("verification:rl:cooldown:email:user@zyntro.com", "verification:rl:window:email:user@zyntro.com")),
                eq("60"),
                eq("900")
        );
    }

    @Test
    void recordSendSetsCooldownAndIncrementsWindowWithoutThrowing() {
        when(redisTemplate.execute(
                any(RedisScript.class),
                eq(List.of("verification:rl:cooldown:email:user@zyntro.com", "verification:rl:window:email:user@zyntro.com")),
                eq("60"),
                eq("900")
        )).thenReturn(1L);

        assertThatCode(() -> rateLimiter.recordSend("email", "user@zyntro.com"))
                .doesNotThrowAnyException();

        verify(redisTemplate, never()).hasKey("verification:rl:cooldown:email:user@zyntro.com");
        verify(redisTemplate).execute(
                any(RedisScript.class),
                eq(List.of("verification:rl:cooldown:email:user@zyntro.com", "verification:rl:window:email:user@zyntro.com")),
                eq("60"),
                eq("900")
        );
    }

    @Test
    void throwsServiceUnavailableWhenRedisFails() {
        when(redisTemplate.hasKey("verification:rl:cooldown:sms:+201001234567"))
                .thenThrow(new RedisConnectionFailureException("Redis down"));

        assertThatThrownBy(() -> rateLimiter.checkAndConsume("sms", "+201001234567"))
                .isInstanceOf(AppException.class)
                .extracting("errorCode", "status")
                .containsExactly("SERVICE_UNAVAILABLE", HttpStatus.SERVICE_UNAVAILABLE);
    }
}
