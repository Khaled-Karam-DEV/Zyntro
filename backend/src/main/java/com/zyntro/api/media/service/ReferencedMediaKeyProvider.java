package com.zyntro.api.media.service;

import java.util.Set;

/** Supplies all object keys currently referenced by persisted catalog documents so orphan cleanup never deletes live media. */
public interface ReferencedMediaKeyProvider {

    Set<String> findAllReferencedMediaKeys();
}
