package com.zyntro.api.search.ratelimit;

public interface SearchRateLimiter {

    void checkIpLimit(String endpointKey, String clientIp);
}
