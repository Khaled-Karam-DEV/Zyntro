package com.zyntro.api.notification.retry;

import com.zyntro.api.notification.config.NotificationProperties;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

class ExponentialBackoffRetryExecutorTest {

    private ExponentialBackoffRetryExecutor createExecutor(int maxAttempts, long initialMs, double multiplier, List<Long> sleeps) {
        NotificationProperties props = new NotificationProperties(
                new NotificationProperties.Mail("smtp", "no-reply@zyntro.local", "ZYNTRO"),
                new NotificationProperties.Sms("mock", "ZYNTRO"),
                new NotificationProperties.Retry(maxAttempts, initialMs, multiplier),
                new NotificationProperties.Async(4, 16, 200)
        );
        return new ExponentialBackoffRetryExecutor(props, sleeps::add);
    }

    @Test
    void succeedsAfterTransientFailuresWithExponentialBackoff() {
        List<Long> sleeps = new ArrayList<>();
        ExponentialBackoffRetryExecutor executor = createExecutor(3, 500L, 2.0, sleeps);
        AtomicInteger attempts = new AtomicInteger();

        boolean result = executor.executeWithRetry("test-op", () -> {
            if (attempts.incrementAndGet() < 3) {
                throw new RuntimeException("transient failure");
            }
        });

        assertThat(result).isTrue();
        assertThat(attempts.get()).isEqualTo(3);
        assertThat(sleeps).containsExactly(500L, 1000L);
    }

    @Test
    void returnsFalseAfterMaxAttemptsExhausted() {
        List<Long> sleeps = new ArrayList<>();
        ExponentialBackoffRetryExecutor executor = createExecutor(3, 250L, 2.0, sleeps);
        AtomicInteger attempts = new AtomicInteger();

        boolean result = executor.executeWithRetry("failing-op", () -> {
            attempts.incrementAndGet();
            throw new RuntimeException("permanent error");
        });

        assertThat(result).isFalse();
        assertThat(attempts.get()).isEqualTo(3);
        assertThat(sleeps).containsExactly(250L, 500L);
    }
}
