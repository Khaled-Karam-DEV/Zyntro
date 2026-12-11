package com.zyntro.api.verification.util;

import com.zyntro.api.auth.security.TokenHashUtil;
import com.zyntro.api.verification.domain.OtpPurpose;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;

public final class OtpGenerator {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private OtpGenerator() {
    }

    public static String generateNumericCode(int length) {
        if (length <= 0 || length > 10) {
            throw new IllegalArgumentException("OTP length must be between 1 and 10");
        }
        int bound = 1;
        for (int i = 0; i < length; i++) {
            bound *= 10;
        }
        int code = SECURE_RANDOM.nextInt(bound);
        return String.format("%0" + length + "d", code);
    }

    public static String hashOtp(OtpPurpose purpose, String phoneE164, String rawOtp) {
        return TokenHashUtil.sha256Hex(purpose.name() + ":" + phoneE164 + ":" + rawOtp);
    }

    public static boolean constantTimeEquals(String a, String b) {
        if (a == null || b == null) {
            return false;
        }
        return MessageDigest.isEqual(
                a.getBytes(StandardCharsets.UTF_8),
                b.getBytes(StandardCharsets.UTF_8)
        );
    }
}
