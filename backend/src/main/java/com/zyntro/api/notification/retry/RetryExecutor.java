package com.zyntro.api.notification.retry;

public interface RetryExecutor {

    boolean executeWithRetry(String operationName, Runnable action);
}
