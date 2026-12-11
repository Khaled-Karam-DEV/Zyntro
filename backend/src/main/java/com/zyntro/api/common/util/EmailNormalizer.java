package com.zyntro.api.common.util;

import java.util.Locale;

/**
 * Shared email normalization utility.
 */
public final class EmailNormalizer {

    private EmailNormalizer() {
    }

    /**
     * Trims and lowercases an email address using {@link Locale#ROOT}; returns {@code null} if null.
     */
    public static String normalize(String email) {
        return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    }
}
