package com.zyntro.api.verification.service;

import com.zyntro.api.common.config.AppProperties;
import com.zyntro.api.common.exception.AppException;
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
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class EmailVerificationService {

    private static final String CHANNEL_EMAIL = "email";

    private final UserRepository userRepository;
    private final VerificationTokenRepository verificationTokenRepository;
    private final VerificationRateLimiter rateLimiter;
    private final NotificationDispatcher notificationDispatcher;
    private final VerificationProperties verificationProperties;
    private final AppProperties appProperties;

    @Transactional
    public void sendVerificationForNewUser(User user) {
        if (user.getEmail() == null || user.isEmailVerified()) {
            return;
        }
        rateLimiter.recordSend(CHANNEL_EMAIL, user.getEmail());
        issueAndDispatch(user);
    }

    @Transactional
    public void resendVerificationByEmail(String rawEmail) {
        String email = EmailNormalizer.normalize(rawEmail);
        rateLimiter.checkAndConsume(CHANNEL_EMAIL, email);

        userRepository.findByEmailIgnoreCaseAndDeletedFalse(email)
                .filter(user -> !user.isEmailVerified())
                .ifPresent(this::issueAndDispatch);
    }

    @Transactional
    public void resendVerificationForAuthenticatedUser(UUID userId) {
        User user = userRepository.findByIdAndDeletedFalse(userId)
                .orElseThrow(() -> new AppException("USER_NOT_FOUND", "User account not found.", HttpStatus.NOT_FOUND));

        if (user.isEmailVerified()) {
            throw new AppException("EMAIL_ALREADY_VERIFIED", "Email address is already verified.", HttpStatus.BAD_REQUEST);
        }
        if (user.getEmail() == null) {
            throw new AppException("EMAIL_MISSING", "No email address associated with this account.", HttpStatus.BAD_REQUEST);
        }

        rateLimiter.checkAndConsume(CHANNEL_EMAIL, user.getEmail());
        issueAndDispatch(user);
    }

    @Transactional
    public void verifyEmail(String rawToken) {
        VerificationToken token = VerificationTokenHelper.findUsableToken(
                verificationTokenRepository, rawToken, VerificationTokenType.EMAIL_VERIFICATION
        );

        User user = userRepository.findByIdAndDeletedFalse(token.getUserId())
                .orElseThrow(VerificationTokenHelper::invalidOrExpiredException);

        if (user.getEmail() == null || !token.getTarget().equalsIgnoreCase(user.getEmail())) {
            throw VerificationTokenHelper.invalidOrExpiredException();
        }

        token.markUsed();
        verificationTokenRepository.save(token);

        if (!user.isEmailVerified()) {
            user.setEmailVerified(true);
            userRepository.save(user);
        }
    }

    private void issueAndDispatch(User user) {
        int ttlMinutes = verificationProperties.token().ttlMinutes();
        String rawToken = VerificationTokenHelper.issueToken(
                verificationTokenRepository,
                user,
                VerificationTokenType.EMAIL_VERIFICATION,
                user.getEmail(),
                ttlMinutes
        );
        String verifyUrl = VerificationTokenHelper.buildFrontendUrl(
                appProperties.frontendBaseUrl(), "/verify-email", rawToken
        );
        String email = user.getEmail();
        String fullName = user.getFullName();
        runAfterCommit(() -> notificationDispatcher.sendVerificationEmailAsync(
                email, fullName, verifyUrl, ttlMinutes
        ));
    }

    private static void runAfterCommit(Runnable action) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    action.run();
                }
            });
        } else {
            action.run();
        }
    }
}
