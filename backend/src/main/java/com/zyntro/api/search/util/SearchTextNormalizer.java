package com.zyntro.api.search.util;

import java.util.Locale;
import java.util.regex.Pattern;

/** Bilingual EN/AR text normalization, query sanitization, and Typesense filter escaping utilities. */
public final class SearchTextNormalizer {

    public static final int MAX_QUERY_LENGTH = 100;

    private static final Pattern ARABIC_DIACRITICS_AND_TATWEEL = Pattern.compile(
            "[\\u0610-\\u061A\\u0640\\u064B-\\u065F\\u0670\\u06D6-\\u06ED]"
    );
    private static final Pattern MULTI_WHITESPACE = Pattern.compile("\\s+");
    private static final Pattern HTML_TAG_PATTERN = Pattern.compile("<[^>]*>");

    private SearchTextNormalizer() {
    }

    /** Strips control characters, collapses whitespace, and caps raw user queries at 100 characters. */
    public static String sanitizeRawQuery(String raw) {
        if (raw == null) {
            return "";
        }
        String cleaned = stripControlChars(raw);
        cleaned = MULTI_WHITESPACE.matcher(cleaned).replaceAll(" ").trim();
        if (cleaned.length() > MAX_QUERY_LENGTH) {
            cleaned = cleaned.substring(0, MAX_QUERY_LENGTH).trim();
        }
        return cleaned;
    }

    /** Normalizes a user search query (Arabic forms, digits, whitespace) and caps at 100 characters. */
    public static String normalizeQueryForSearch(String raw) {
        String sanitized = sanitizeRawQuery(raw);
        if (sanitized.isEmpty()) {
            return "";
        }
        String normalized = normalizeDocumentText(sanitized);
        if (normalized.length() > MAX_QUERY_LENGTH) {
            normalized = normalized.substring(0, MAX_QUERY_LENGTH).trim();
        }
        return normalized;
    }

    /**
     * Normalizes document text for bilingual indexing and matching:
     * removes Arabic diacritics and tatweel, unifies alef/teh marbuta/alef maksura,
     * converts Eastern/Persian digits to ASCII 0-9, and lowercases Latin text.
     */
    public static String normalizeDocumentText(String raw) {
        if (raw == null || raw.isBlank()) {
            return "";
        }
        String noControl = stripControlChars(raw);
        String stripped = ARABIC_DIACRITICS_AND_TATWEEL.matcher(noControl).replaceAll("");
        StringBuilder sb = new StringBuilder(stripped.length());
        for (int i = 0; i < stripped.length(); i++) {
            char ch = stripped.charAt(i);
            sb.append(normalizeChar(ch));
        }
        String collapsed = MULTI_WHITESPACE.matcher(sb.toString()).replaceAll(" ").trim();
        return collapsed.toLowerCase(Locale.ROOT);
    }

    /** Escapes and wraps a string value in backticks for safe Typesense filter_by clauses. */
    public static String escapeFilterValue(String raw) {
        if (raw == null) {
            return "``";
        }
        String cleaned = stripControlChars(raw).trim();
        String escaped = cleaned
                .replace("\\", "\\\\")
                .replace("`", "\\`");
        return "`" + escaped + "`";
    }

    /** Removes any HTML tags so typeahead suggestion strings remain strictly plain text. */
    public static String toPlainText(String raw) {
        if (raw == null) {
            return "";
        }
        String noTags = HTML_TAG_PATTERN.matcher(raw).replaceAll("");
        return MULTI_WHITESPACE.matcher(stripControlChars(noTags)).replaceAll(" ").trim();
    }

    private static String stripControlChars(String input) {
        StringBuilder sb = new StringBuilder(input.length());
        for (int i = 0; i < input.length(); i++) {
            char ch = input.charAt(i);
            if (Character.isISOControl(ch)) {
                sb.append(' ');
            } else {
                sb.append(ch);
            }
        }
        return sb.toString();
    }

    private static char normalizeChar(char ch) {
        return switch (ch) {
            case '\u0623', '\u0625', '\u0622', '\u0671' -> '\u0627'; // أ إ آ ٱ -> ا
            case '\u0629' -> '\u0647'; // ة -> ه
            case '\u0649' -> '\u064A'; // ى -> ي
            default -> {
                if (ch >= '\u0660' && ch <= '\u0669') {
                    yield (char) ('0' + (ch - '\u0660'));
                }
                if (ch >= '\u06F0' && ch <= '\u06F9') {
                    yield (char) ('0' + (ch - '\u06F0'));
                }
                yield ch;
            }
        };
    }
}
