package com.zyntro.api.verification.service;

import com.zyntro.api.auth.security.TokenHashUtil;
import com.zyntro.api.common.exception.AppException;
import com.zyntro.api.user.domain.User;
import com.zyntro.api.verification.domain.VerificationToken;
import com.zyntro.api.verification.domain.VerificationTokenType;
import com.zyntro.api.verification.repository.VerificationTokenRepository;
import org.springframework.http.HttpStatus;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

final class VerificationTokenHelper {

    private VerificationTokenHelper() {
    }

    static String issueToken(
            VerificationTokenRepository repository,
            User user,
            VerificationTokenType type,
            String target,
            int ttlMinutes
    ) {
        repository.revokeActiveByUserIdAndType(user.getId(), type);

        String rawToken = TokenHashUtil.generateOpaqueToken();
        VerificationToken entity = new VerificationToken();
        entity.setUserId(user.getId());
        entity.setTokenHash(TokenHashUtil.sha256Hex(rawToken));
        entity.setTokenType(type);
        entity.setTarget(target);
        entity.setExpiresAt(Instant.now().plus(ttlMinutes, ChronoUnit.MINUTES));

        repository.save(entity);
        return rawToken;
    }

    static VerificationToken findUsableToken(
            VerificationTokenRepository repository,
            String rawToken,
            VerificationTokenType type
    ) {
        if (rawToken == null || rawToken.isBlank()) {
            throw invalidOrExpiredException();
        }
        String hash = TokenHashUtil.sha256Hex(rawToken.trim());
        VerificationToken token = repository.findByTokenHashAndTokenType(hash, type)
                .orElseThrow(VerificationTokenHelper::invalidOrExpiredException);

        if (!token.isUsable()) {
            throw invalidOrExpiredException();
        }
        return token;
    }

    static String buildFrontendUrl(String baseUrl, String path, String rawToken) {
        String normalizedBase = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        return normalizedBase + path + "?token=" + rawToken;
    }

    static AppException invalidOrExpiredException() {
        return new AppException(
                "INVALID_OR_EXPIRED_TOKEN",
                "Verification link is invalid or has expired.",
                HttpStatus.BAD_REQUEST
        );
    }
}
