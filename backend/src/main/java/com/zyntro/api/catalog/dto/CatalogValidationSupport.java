package com.zyntro.api.catalog.dto;

import com.zyntro.api.common.exception.AppException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

/** Shared validation and normalization helpers for catalog slugs, field keys, URLs, and locales. */
public final class CatalogValidationSupport {

    private static final int MAX_SLUG_LENGTH = 140;
    private static final Pattern KEBAB_SLUG = Pattern.compile("^[a-z0-9]+(?:-[a-z0-9]+)*$");
    private static final Pattern SNAKE_KEY = Pattern.compile("^[a-z][a-z0-9_]{1,63}$");

    private CatalogValidationSupport() {
    }

    public static String normalizeLocale(String rawLocale) {
        return rawLocale != null && "ar".equalsIgnoreCase(rawLocale.trim()) ? "ar" : "en";
    }

    public static String normalizeSlug(String rawSlug) {
        if (rawSlug == null) {
            throw new AppException("INVALID_SLUG", "Slug is required.", HttpStatus.BAD_REQUEST);
        }
        String normalized = rawSlug.trim().toLowerCase(Locale.ROOT);
        if (normalized.length() > MAX_SLUG_LENGTH) {
            throw new AppException(
                    "INVALID_SLUG",
                    "Slug must not exceed " + MAX_SLUG_LENGTH + " characters.",
                    HttpStatus.BAD_REQUEST
            );
        }
        if (!KEBAB_SLUG.matcher(normalized).matches()) {
            throw new AppException(
                    "INVALID_SLUG",
                    "Slug '" + normalized + "' must use lowercase letters, numbers, and hyphens only.",
                    HttpStatus.BAD_REQUEST
            );
        }
        return normalized;
    }

    public static boolean isValidKebabSlug(String rawSlug) {
        if (rawSlug == null) {
            return false;
        }
        String normalized = rawSlug.trim().toLowerCase(Locale.ROOT);
        return normalized.length() <= MAX_SLUG_LENGTH && KEBAB_SLUG.matcher(normalized).matches();
    }

    public static String normalizeSnakeKey(String rawKey) {
        if (rawKey == null) {
            throw new AppException("INVALID_SPEC_TEMPLATE", "Spec field key is required.", HttpStatus.BAD_REQUEST);
        }
        String normalized = rawKey.trim().toLowerCase(Locale.ROOT);
        if (!SNAKE_KEY.matcher(normalized).matches()) {
            throw new AppException(
                    "INVALID_SPEC_TEMPLATE",
                    "Field key '" + normalized + "' must start with a letter and use lowercase snake_case.",
                    HttpStatus.BAD_REQUEST
            );
        }
        return normalized;
    }

    public static boolean isSafeOptionalUrl(String url) {
        if (url == null || url.isBlank()) {
            return true;
        }
        String trimmed = url.trim();
        if (trimmed.startsWith("/") && !trimmed.startsWith("//") && !trimmed.startsWith("/\\")) {
            return true;
        }
        return trimmed.toLowerCase(Locale.ROOT).startsWith("https://");
    }

    public static String cleanOptionalText(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    public static String fallbackText(String primary, String secondary) {
        return (primary != null && !primary.isBlank()) ? primary : (secondary == null ? "" : secondary);
    }

    public static void verifyOptimisticVersion(Long expectedVersion, Long actualVersion) {
        if (expectedVersion != null && !Objects.equals(expectedVersion, actualVersion)) {
            throw new OptimisticLockingFailureException(
                    "Version mismatch: expected " + expectedVersion + " but current is " + actualVersion
            );
        }
    }

    public static List<String> appendPreviousSlug(
            List<String> existingPrevious,
            String oldSlug,
            String nextSlug,
            int maxEntries
    ) {
        List<String> prev = new ArrayList<>(existingPrevious == null ? List.of() : existingPrevious);
        prev.remove(nextSlug);
        if (oldSlug != null && !oldSlug.isBlank() && !prev.contains(oldSlug)) {
            prev.add(oldSlug);
        }
        while (prev.size() > maxEntries) {
            prev.remove(0);
        }
        return prev;
    }
}
