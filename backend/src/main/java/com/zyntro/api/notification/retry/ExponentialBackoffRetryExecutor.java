package com.zyntro.api.notification.retry;

import com.zyntro.api.notification.config.NotificationProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class ExponentialBackoffRetryExecutor implements RetryExecutor {

    @FunctionalInterface
    public interface Sleeper {
        void sleep(long millis) throws InterruptedException;
    }

    private final NotificationProperties notificationProperties;
    private final Sleeper sleeper;

    @Autowired
    public ExponentialBackoffRetryExecutor(NotificationProperties notificationProperties) {
        this(notificationProperties, Thread::sleep);
    }

    public ExponentialBackoffRetryExecutor(NotificationProperties notificationProperties, Sleeper sleeper) {
        this.notificationProperties = notificationProperties;
        this.sleeper = sleeper;
    }

    @Override
    public boolean executeWithRetry(String operationName, Runnable action) {
        NotificationProperties.Retry retry = notificationProperties.retry();
        int maxAttempts = Math.max(1, retry.maxAttempts());
        long delayMs = Math.max(0L, retry.initialBackoffMs());
        double multiplier = Math.max(1.0, retry.multiplier());

        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                action.run();
                return true;
            } catch (RuntimeException ex) {
                if (attempt == maxAttempts) {
                    log.error("Operation '{}' failed permanently after {} attempts", operationName, maxAttempts, ex);
                    return false;
                }
                log.warn("Operation '{}' failed on attempt {}/{}; retrying in {} ms ({})",
                        operationName, attempt, maxAttempts, delayMs, ex.getMessage());
                if (delayMs > 0) {
                    try {
                        sleeper.sleep(delayMs);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        log.error("Retry sleep interrupted for operation '{}'", operationName, ie);
                        return false;
                    }
                    delayMs = Math.round(delayMs * multiplier);
                }
            }
        }
        return false;
    }
}
