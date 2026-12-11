package com.zyntro.api.storefront.cache;

import com.fasterxml.jackson.core.type.TypeReference;

import java.time.Duration;
import java.util.function.Function;
import java.util.function.Supplier;

public interface StorefrontCacheService {

    <T> T getOrLoad(
            String key,
            TypeReference<T> typeRef,
            Duration defaultTtl,
            Supplier<T> loader,
            Function<T, Duration> ttlCapCalculator
    );

    void evictAll();
}
