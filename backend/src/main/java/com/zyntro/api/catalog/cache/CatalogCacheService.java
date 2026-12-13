package com.zyntro.api.catalog.cache;

import com.fasterxml.jackson.core.type.TypeReference;

import java.util.function.Supplier;

/** Cache-aside abstraction for MongoDB catalog read projections. */
public interface CatalogCacheService {

    <T> T getOrLoad(String keySuffix, TypeReference<T> typeRef, Supplier<T> loader);

    void evictAll();
}
