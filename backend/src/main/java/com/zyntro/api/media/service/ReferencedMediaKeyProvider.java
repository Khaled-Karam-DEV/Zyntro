package com.zyntro.api.media.service;

import java.util.Set;
import java.util.stream.Collectors;

/** Supplies referenced object keys from persisted catalog documents so orphan cleanup never deletes live media. */
public interface ReferencedMediaKeyProvider {

    Set<String> findAllReferencedMediaKeys();

    default Set<String> findReferencedMediaKeysIn(Set<String> candidateKeys) {
        if (candidateKeys == null || candidateKeys.isEmpty()) {
            return Set.of();
        }
        Set<String> all = findAllReferencedMediaKeys();
        return candidateKeys.stream()
                .filter(all::contains)
                .collect(Collectors.toSet());
    }
}
