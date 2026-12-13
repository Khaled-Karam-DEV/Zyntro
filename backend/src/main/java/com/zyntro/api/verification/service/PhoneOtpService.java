package com.zyntro.api.verification.service;

import com.zyntro.api.auth.dto.AuthResponse;
import com.zyntro.api.auth.service.AuthService;
import com.zyntro.api.common.exception.AppException;
import com.zyntro.api.common.util.PhoneNormalizer;
import com.zyntro.api.notification.service.NotificationDispatcher;
import com.zyntro.api.user.domain.User;
import com.zyntro.api.user.dto.UserProfileDto;
import com.zyntro.api.user.repository.UserRepository;
import com.zyntro.api.verification.config.VerificationProperties;
import com.zyntro.api.verification.domain.OtpPurpose;
import com.zyntro.api.verification.ratelimit.VerificationRateLimiter;
import com.zyntro.api.verification.store.OtpStore;
import com.zyntro.api.verification.util.OtpGenerator;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Duration;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class PhoneOtpService {

    private static final String CHANNEL_SMS = "sms";

    private final UserRepository userRepository;
    private final OtpStore otpStore;
    private final VerificationRateLimiter rateLimiter;
    private final NotificationDispatcher notificationDispatcher;
    private final VerificationProperties verificationProperties;
    private final AuthService authService;

    @Transactional
    public void sendPhoneVerificationOtp(UUID userId, String rawPhone) {
        String phoneE164 = PhoneNormalizer.normalizeRequired(rawPhone);
        User user = userRepository.findByIdAndDeletedFalse(userId)
                .orElseThrow(() -> new AppException("USER_NOT_FOUND", "User account not found.", HttpStatus.NOT_FOUND));

        if (!phoneE164.equals(user.getPhone()) && userRepository.existsByPhone(phoneE164)) {
            throw new AppException("PHONE_IN_USE", "An account with this phone number already exists.", HttpStatus.CONFLICT);
        }
        if (phoneE164.equals(user.getPhone()) && user.isPhoneVerified()) {
            throw new AppException("PHONE_ALREADY_VERIFIED", "Phone number is already verified.", HttpStatus.BAD_REQUEST);
        }

        generateStoreAndSendOtp(OtpPurpose.PHONE_VERIFICATION, phoneE164);
    }

    @Transactional
    public UserProfileDto verifyPhoneOtp(UUID userId, String rawPhone, String rawCode) {
        String phoneE164 = PhoneNormalizer.normalizeRequired(rawPhone);
        User user = userRepository.findByIdAndDeletedFalse(userId)
                .orElseThrow(() -> new AppException("USER_NOT_FOUND", "User account not found.", HttpStatus.NOT_FOUND));

        if (!phoneE164.equals(user.getPhone()) && userRepository.existsByPhone(phoneE164)) {
            throw new AppException("PHONE_IN_USE", "An account with this phone number already exists.", HttpStatus.CONFLICT);
        }

        verifyAndConsumeOtp(OtpPurpose.PHONE_VERIFICATION, phoneE164, rawCode);

        user.setPhone(phoneE164);
        user.setPhoneVerified(true);
        return UserProfileDto.from(userRepository.save(user));
    }

    @Transactional(readOnly = true)
    public void sendPhoneLoginOtp(String rawPhone) {
        String phoneE164 = PhoneNormalizer.normalizeRequired(rawPhone);
        rateLimiter.checkAndConsume(CHANNEL_SMS, phoneE164);

        userRepository.findByPhoneAndDeletedFalse(phoneE164)
                .ifPresent(user -> storeAndDispatchOtp(OtpPurpose.PHONE_LOGIN, phoneE164));
    }

    @Transactional
    public AuthResponse verifyPhoneLoginOtp(String rawPhone, String rawCode) {
        String phoneE164 = PhoneNormalizer.normalizeRequired(rawPhone);
        verifyAndConsumeOtp(OtpPurpose.PHONE_LOGIN, phoneE164, rawCode);

        User user = userRepository.findByPhoneAndDeletedFalse(phoneE164)
                .orElseThrow(() -> new AppException("INVALID_CREDENTIALS", "Invalid phone number or verification code.", HttpStatus.UNAUTHORIZED));

        if (!user.isPhoneVerified()) {
            user.setPhoneVerified(true);
            user = userRepository.save(user);
        }

        return authService.issueSessionForUser(user);
    }

    private void generateStoreAndSendOtp(OtpPurpose purpose, String phoneE164) {
        rateLimiter.checkAndConsume(CHANNEL_SMS, phoneE164);
        storeAndDispatchOtp(purpose, phoneE164);
    }

    private void storeAndDispatchOtp(OtpPurpose purpose, String phoneE164) {
        VerificationProperties.Otp otpProps = verificationProperties.otp();
        String code = OtpGenerator.generateNumericCode(otpProps.length());
        String hash = OtpGenerator.hashOtp(purpose, phoneE164, code);
        Duration ttl = Duration.ofSeconds(otpProps.ttlSeconds());

        otpStore.save(purpose, phoneE164, hash, ttl);
        int ttlMinutes = Math.max(1, (int) Math.ceil(otpProps.ttlSeconds() / 60.0));
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    notificationDispatcher.sendOtpSmsAsync(phoneE164, code, ttlMinutes);
                }
            });
        } else {
            notificationDispatcher.sendOtpSmsAsync(phoneE164, code, ttlMinutes);
        }
    }

    private void verifyAndConsumeOtp(OtpPurpose purpose, String phoneE164, String rawCode) {
        OtpStore.OtpRecord record = otpStore.find(purpose, phoneE164)
                .orElseThrow(() -> new AppException(
                        "OTP_EXPIRED_OR_NOT_FOUND",
                        "Verification code has expired or was not requested.",
                        HttpStatus.BAD_REQUEST
                ));

        String candidateHash = OtpGenerator.hashOtp(purpose, phoneE164, rawCode.trim());
        if (!OtpGenerator.constantTimeEquals(record.hash(), candidateHash)) {
            long attempts = otpStore.incrementAttempts(purpose, phoneE164);
            int maxAttempts = verificationProperties.otp().maxAttempts();
            if (attempts >= maxAttempts) {
                otpStore.delete(purpose, phoneE164);
                throw new AppException(
                        "OTP_MAX_ATTEMPTS_EXCEEDED",
                        "Too many incorrect attempts. Please request a new verification code.",
                        HttpStatus.TOO_MANY_REQUESTS
                );
            }
            long remaining = maxAttempts - attempts;
            throw new AppException(
                    "INVALID_OTP",
                    "Invalid verification code. " + remaining + " attempt(s) remaining.",
                    HttpStatus.BAD_REQUEST
            );
        }

        otpStore.delete(purpose, phoneE164);
    }
}
