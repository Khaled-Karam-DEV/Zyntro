package com.zyntro.api.delivery.cache;

import com.fasterxml.jackson.core.type.TypeReference;

import java.util.function.Supplier;

public interface DeliveryCacheService {
    <T> T getOrLoad(String key, TypeReference<T> typeRef, Supplier<T> loader);
}
