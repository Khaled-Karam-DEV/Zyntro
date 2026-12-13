package com.zyntro.api.verification.service;

import com.zyntro.api.auth.config.JwtProperties;
import com.zyntro.api.auth.repository.RefreshTokenRepository;
import com.zyntro.api.auth.security.TokenBlacklistService;
import com.zyntro.api.common.config.AppProperties;
import com.zyntro.api.common.util.EmailNormalizer;
import com.zyntro.api.notification.service.NotificationDispatcher;
import com.zyntro.api.user.domain.User;
import com.zyntro.api.user.repository.UserRepository;
import com.zyntro.api.verification.config.VerificationProperties;
import com.zyntro.api.verification.domain.VerificationToken;
import com.zyntro.api.verification.domain.VerificationTokenType;
import com.zyntro.api.verification.ratelimit.VerificationRateLimiter;
import com.zyntro.api.verification.repository.VerificationTokenRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Duration;
import java.time.Instant;

@Service
@RequiredArgsConstructor
public class PasswordResetService {

    private static final String CHANNEL_EMAIL_RESET = "email-reset";

    private final UserRepository userRepository;
    private final VerificationTokenRepository verificationTokenRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final TokenBlacklistService tokenBlacklistService;
    private final JwtProperties jwtProperties;
    private final VerificationRateLimiter rateLimiter;
    private final NotificationDispatcher notificationDispatcher;
    private final PasswordEncoder passwordEncoder;
    private final VerificationProperties verificationProperties;
    private final AppProperties appProperties;

    @Transactional
    public void requestPasswordReset(String rawEmail) {
        String email = EmailNormalizer.normalize(rawEmail);
        rateLimiter.checkAndConsume(CHANNEL_EMAIL_RESET, email);

        userRepository.findByEmailIgnoreCaseAndDeletedFalse(email).ifPresent(user -> {
            int ttlMinutes = verificationProperties.token().ttlMinutes();
            String rawToken = VerificationTokenHelper.issueToken(
                    verificationTokenRepository,
                    user,
                    VerificationTokenType.PASSWORD_RESET,
                    user.getEmail(),
                    ttlMinutes
            );
            String resetUrl = VerificationTokenHelper.buildFrontendUrl(
                    appProperties.frontendBaseUrl(), "/reset-password", rawToken
            );
            String emailAddr = user.getEmail();
            String fullName = user.getFullName();
            if (TransactionSynchronizationManager.isSynchronizationActive()) {
                TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                    @Override
                    public void afterCommit() {
                        notificationDispatcher.sendPasswordResetEmailAsync(emailAddr, fullName, resetUrl, ttlMinutes);
                    }
                });
            } else {
                notificationDispatcher.sendPasswordResetEmailAsync(emailAddr, fullName, resetUrl, ttlMinutes);
            }
        });
    }

    @Transactional
    public void confirmPasswordReset(String rawToken, String newPassword) {
        VerificationToken token = VerificationTokenHelper.findUsableToken(
                verificationTokenRepository, rawToken, VerificationTokenType.PASSWORD_RESET
        );

        User user = userRepository.findByIdAndDeletedFalse(token.getUserId())
                .orElseThrow(VerificationTokenHelper::invalidOrExpiredException);

        user.setPasswordHash(passwordEncoder.encode(newPassword));
        userRepository.save(user);

        token.markUsed();
        verificationTokenRepository.save(token);

        Instant now = Instant.now();
        refreshTokenRepository.revokeAllByUserId(user.getId(), now);
        tokenBlacklistService.revokeAllUserTokensBefore(
                user.getId(),
                now,
                Duration.ofMillis(jwtProperties.accessTokenExpirationMs())
        );
    }
}
