package com.zyntro.api.common.util;

import com.zyntro.api.common.exception.AppException;
import org.springframework.http.HttpStatus;

import java.util.regex.Pattern;

/**
 * Shared phone normalization and E.164 validation utility.
 */
public final class PhoneNormalizer {

    private static final Pattern E164_PATTERN = Pattern.compile("^\\+[1-9]\\d{6,14}$");
    private static final Pattern EGYPT_LOCAL_PATTERN = Pattern.compile("^01[0125]\\d{8}$");
    private static final Pattern STRIP_CHARS_PATTERN = Pattern.compile("[\\s\\-.()]");

    private PhoneNormalizer() {
    }

    /**
     * Normalizes and validates a required phone number to strict E.164 format.
     */
    public static String normalizeRequired(String rawPhone) {
        if (rawPhone == null || rawPhone.isBlank()) {
            throw invalidPhoneException();
        }
        return normalizeAndValidate(rawPhone);
    }

    /**
     * Normalizes an optional phone number; returns {@code null} if null or blank.
     */
    public static String normalizeOptional(String rawPhone) {
        if (rawPhone == null || rawPhone.isBlank()) {
            return null;
        }
        return normalizeAndValidate(rawPhone);
    }

    /**
     * Masks a phone number for safe logging while keeping the country prefix and last 4 digits.
     */
    public static String mask(String phoneE164) {
        if (phoneE164 == null || phoneE164.length() <= 6) {
            return "***";
        }
        int prefixEnd = Math.min(4, phoneE164.length() - 4);
        String prefix = phoneE164.substring(0, prefixEnd);
        String suffix = phoneE164.substring(phoneE164.length() - 4);
        return prefix + "****" + suffix;
    }

    private static String normalizeAndValidate(String rawPhone) {
        String compact = STRIP_CHARS_PATTERN.matcher(rawPhone.trim()).replaceAll("");
        if (compact.startsWith("00")) {
            compact = "+" + compact.substring(2);
        } else if (EGYPT_LOCAL_PATTERN.matcher(compact).matches()) {
            compact = "+20" + compact.substring(1);
        }

        if (!E164_PATTERN.matcher(compact).matches()) {
            throw invalidPhoneException();
        }
        return compact;
    }

    private static AppException invalidPhoneException() {
        return new AppException(
                "INVALID_PHONE_FORMAT",
                "Phone number must be a valid E.164 number (e.g., +201001234567).",
                HttpStatus.BAD_REQUEST
        );
    }
}
