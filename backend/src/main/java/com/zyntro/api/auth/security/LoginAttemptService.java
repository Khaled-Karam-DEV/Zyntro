package com.zyntro.api.auth.security;

public interface LoginAttemptService {

    void assertNotLocked(String key);

    void recordFailure(String key);

    void recordSuccess(String key);
}
