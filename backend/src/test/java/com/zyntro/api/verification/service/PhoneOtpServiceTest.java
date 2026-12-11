package com.zyntro.api.verification.service;

import com.zyntro.api.auth.domain.Role;
import com.zyntro.api.auth.dto.AuthResponse;
import com.zyntro.api.auth.dto.UserSummaryDto;
import com.zyntro.api.auth.service.AuthService;
import com.zyntro.api.common.exception.AppException;
import com.zyntro.api.notification.service.NotificationDispatcher;
import com.zyntro.api.user.domain.User;
import com.zyntro.api.user.dto.UserProfileDto;
import com.zyntro.api.user.repository.UserRepository;
import com.zyntro.api.verification.config.VerificationProperties;
import com.zyntro.api.verification.domain.OtpPurpose;
import com.zyntro.api.verification.ratelimit.VerificationRateLimiter;
import com.zyntro.api.verification.store.OtpStore;
import com.zyntro.api.verification.util.OtpGenerator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PhoneOtpServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private OtpStore otpStore;
    @Mock
    private VerificationRateLimiter rateLimiter;
    @Mock
    private NotificationDispatcher notificationDispatcher;
    @Mock
    private AuthService authService;

    private PhoneOtpService phoneOtpService;

    @BeforeEach
    void setUp() {
        VerificationProperties props = new VerificationProperties(
                true,
                new VerificationProperties.Otp(6, 300, 5),
                new VerificationProperties.Token(30),
                new VerificationProperties.RateLimit(60, 3, 15)
        );
        phoneOtpService = new PhoneOtpService(
                userRepository, otpStore, rateLimiter, notificationDispatcher, props, authService
        );
    }

    @Test
    void sendPhoneVerificationOtpStoresHashedOtpAndDispatchesAsyncSms() {
        UUID userId = UUID.randomUUID();
        User user = new User();
        user.setId(userId);
        user.setEmail("ahmed@zyntro.com");
        user.setFullName("Ahmed");

        when(userRepository.findByIdAndDeletedFalse(userId)).thenReturn(Optional.of(user));
        when(userRepository.existsByPhone("+201012345678")).thenReturn(false);

        phoneOtpService.sendPhoneVerificationOtp(userId, "0101 234 5678");

        verify(userRepository, never()).save(any());
        assertThat(user.getPhone()).isNull();
        verify(rateLimiter).checkAndConsume("sms", "+201012345678");
        ArgumentCaptor<String> hashCaptor = ArgumentCaptor.forClass(String.class);
        verify(otpStore).save(eq(OtpPurpose.PHONE_VERIFICATION), eq("+201012345678"), hashCaptor.capture(), eq(Duration.ofSeconds(300)));
        assertThat(hashCaptor.getValue()).hasSize(64);

        ArgumentCaptor<String> otpCodeCaptor = ArgumentCaptor.forClass(String.class);
        verify(notificationDispatcher).sendOtpSmsAsync(eq("+201012345678"), otpCodeCaptor.capture(), eq(5));
        assertThat(otpCodeCaptor.getValue()).matches("^\\d{6}$");
        assertThat(hashCaptor.getValue())
                .isEqualTo(OtpGenerator.hashOtp(OtpPurpose.PHONE_VERIFICATION, "+201012345678", otpCodeCaptor.getValue()));
    }

    @Test
    void verifyPhoneOtpMarksUserPhoneVerifiedAndDeletesOtp() {
        UUID userId = UUID.randomUUID();
        User user = new User();
        user.setId(userId);
        user.setEmail("ahmed@zyntro.com");
        user.setFullName("Ahmed");
        user.setPhone("+201012345678");
        user.setRole(Role.CUSTOMER);

        String hash = OtpGenerator.hashOtp(OtpPurpose.PHONE_VERIFICATION, "+201012345678", "482910");
        when(userRepository.findByIdAndDeletedFalse(userId)).thenReturn(Optional.of(user));
        when(otpStore.find(OtpPurpose.PHONE_VERIFICATION, "+201012345678"))
                .thenReturn(Optional.of(new OtpStore.OtpRecord(hash, 0)));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        UserProfileDto profile = phoneOtpService.verifyPhoneOtp(userId, "01012345678", "482910");

        assertThat(profile.phoneVerified()).isTrue();
        assertThat(profile.phone()).isEqualTo("+201012345678");
        verify(otpStore).delete(OtpPurpose.PHONE_VERIFICATION, "+201012345678");
    }

    @Test
    void verifyPhoneOtpPersistsNewPhoneOnlyAfterVerification() {
        UUID userId = UUID.randomUUID();
        User user = new User();
        user.setId(userId);
        user.setEmail("ahmed@zyntro.com");
        user.setFullName("Ahmed");
        user.setRole(Role.CUSTOMER);

        String hash = OtpGenerator.hashOtp(OtpPurpose.PHONE_VERIFICATION, "+201012345678", "482910");
        when(userRepository.findByIdAndDeletedFalse(userId)).thenReturn(Optional.of(user));
        when(userRepository.existsByPhone("+201012345678")).thenReturn(false);
        when(otpStore.find(OtpPurpose.PHONE_VERIFICATION, "+201012345678"))
                .thenReturn(Optional.of(new OtpStore.OtpRecord(hash, 0)));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        UserProfileDto profile = phoneOtpService.verifyPhoneOtp(userId, "01012345678", "482910");

        assertThat(profile.phone()).isEqualTo("+201012345678");
        assertThat(profile.phoneVerified()).isTrue();
        verify(userRepository).save(user);
    }

    @Test
    void wrongOtpDeletesKeyOnFifthAttempt() {
        UUID userId = UUID.randomUUID();
        User user = new User();
        user.setId(userId);
        user.setPhone("+201012345678");

        String correctHash = OtpGenerator.hashOtp(OtpPurpose.PHONE_VERIFICATION, "+201012345678", "123456");
        when(userRepository.findByIdAndDeletedFalse(userId)).thenReturn(Optional.of(user));
        when(otpStore.find(OtpPurpose.PHONE_VERIFICATION, "+201012345678"))
                .thenReturn(Optional.of(new OtpStore.OtpRecord(correctHash, 4)));
        when(otpStore.incrementAttempts(OtpPurpose.PHONE_VERIFICATION, "+201012345678")).thenReturn(5L);

        assertThatThrownBy(() -> phoneOtpService.verifyPhoneOtp(userId, "+201012345678", "000000"))
                .isInstanceOf(AppException.class)
                .extracting("errorCode", "status")
                .containsExactly("OTP_MAX_ATTEMPTS_EXCEEDED", HttpStatus.TOO_MANY_REQUESTS);

        verify(otpStore).delete(OtpPurpose.PHONE_VERIFICATION, "+201012345678");
    }

    @Test
    void verifyPhoneLoginOtpIssuesSessionForUser() {
        UUID userId = UUID.randomUUID();
        User user = new User();
        user.setId(userId);
        user.setEmail("ahmed@zyntro.com");
        user.setFullName("Ahmed");
        user.setPhone("+201012345678");
        user.setPhoneVerified(true);
        user.setRole(Role.CUSTOMER);

        String hash = OtpGenerator.hashOtp(OtpPurpose.PHONE_LOGIN, "+201012345678", "654321");
        when(otpStore.find(OtpPurpose.PHONE_LOGIN, "+201012345678"))
                .thenReturn(Optional.of(new OtpStore.OtpRecord(hash, 0)));
        when(userRepository.findByPhoneAndDeletedFalse("+201012345678")).thenReturn(Optional.of(user));

        AuthResponse expected = AuthResponse.bearer("jwt", "ref", Instant.now().plusSeconds(900), UserSummaryDto.from(user));
        when(authService.issueSessionForUser(user)).thenReturn(expected);

        AuthResponse actual = phoneOtpService.verifyPhoneLoginOtp("01012345678", "654321");
        assertThat(actual.accessToken()).isEqualTo("jwt");
        verify(otpStore).delete(OtpPurpose.PHONE_LOGIN, "+201012345678");
    }
}
