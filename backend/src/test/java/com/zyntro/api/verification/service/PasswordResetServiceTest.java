package com.zyntro.api.verification.service;

import com.zyntro.api.auth.config.JwtProperties;
import com.zyntro.api.auth.repository.RefreshTokenRepository;
import com.zyntro.api.auth.security.TokenBlacklistService;
import com.zyntro.api.auth.security.TokenHashUtil;
import com.zyntro.api.common.config.AppProperties;
import com.zyntro.api.common.exception.AppException;
import com.zyntro.api.notification.service.NotificationDispatcher;
import com.zyntro.api.user.domain.User;
import com.zyntro.api.user.repository.UserRepository;
import com.zyntro.api.verification.config.VerificationProperties;
import com.zyntro.api.verification.domain.VerificationToken;
import com.zyntro.api.verification.domain.VerificationTokenType;
import com.zyntro.api.verification.ratelimit.VerificationRateLimiter;
import com.zyntro.api.verification.repository.VerificationTokenRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PasswordResetServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private VerificationTokenRepository tokenRepository;
    @Mock
    private RefreshTokenRepository refreshTokenRepository;
    @Mock
    private TokenBlacklistService tokenBlacklistService;
    @Mock
    private VerificationRateLimiter rateLimiter;
    @Mock
    private NotificationDispatcher notificationDispatcher;

    private PasswordEncoder passwordEncoder;
    private PasswordResetService service;

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder();
        VerificationProperties props = new VerificationProperties(
                true,
                new VerificationProperties.Otp(6, 300, 5),
                new VerificationProperties.Token(30),
                new VerificationProperties.RateLimit(60, 3, 15)
        );
        AppProperties appProps = new AppProperties("ZYNTRO", "http://localhost:3000", "zyntro");
        JwtProperties jwtProps = new JwtProperties("test-secret", 900_000L, 2_592_000_000L, 10L, false);
        service = new PasswordResetService(
                userRepository,
                tokenRepository,
                refreshTokenRepository,
                tokenBlacklistService,
                jwtProps,
                rateLimiter,
                notificationDispatcher,
                passwordEncoder,
                props,
                appProps
        );
    }

    @Test
    void requestPasswordResetDispatchesResetEmail() {
        UUID userId = UUID.randomUUID();
        User user = new User();
        user.setId(userId);
        user.setEmail("user@zyntro.com");
        user.setFullName("Omar");

        when(userRepository.findByEmailIgnoreCaseAndDeletedFalse("user@zyntro.com")).thenReturn(Optional.of(user));

        service.requestPasswordReset("USER@ZYNTRO.COM");

        verify(rateLimiter).checkAndConsume("email-reset", "user@zyntro.com");
        verify(tokenRepository).revokeActiveByUserIdAndType(userId, VerificationTokenType.PASSWORD_RESET);

        ArgumentCaptor<String> urlCaptor = ArgumentCaptor.forClass(String.class);
        verify(notificationDispatcher).sendPasswordResetEmailAsync(
                eq("user@zyntro.com"), eq("Omar"), urlCaptor.capture(), eq(30)
        );
        assertThat(urlCaptor.getValue()).startsWith("http://localhost:3000/reset-password?token=");
    }

    @Test
    void confirmPasswordResetUpdatesPasswordAndRevokesRefreshTokens() {
        UUID userId = UUID.randomUUID();
        String rawToken = "reset-token-123";

        VerificationToken token = new VerificationToken();
        token.setUserId(userId);
        token.setTokenHash(TokenHashUtil.sha256Hex(rawToken));
        token.setTokenType(VerificationTokenType.PASSWORD_RESET);
        token.setTarget("user@zyntro.com");
        token.setExpiresAt(Instant.now().plusSeconds(600));

        User user = new User();
        user.setId(userId);
        user.setEmail("user@zyntro.com");
        user.setPasswordHash(passwordEncoder.encode("OldPassword123!"));

        when(tokenRepository.findByTokenHashAndTokenType(token.getTokenHash(), VerificationTokenType.PASSWORD_RESET))
                .thenReturn(Optional.of(token));
        when(userRepository.findByIdAndDeletedFalse(userId)).thenReturn(Optional.of(user));

        service.confirmPasswordReset(rawToken, "NewStrongPass456!");

        assertThat(passwordEncoder.matches("NewStrongPass456!", user.getPasswordHash())).isTrue();
        assertThat(token.isUsed()).isTrue();
        verify(refreshTokenRepository).revokeAllByUserId(eq(userId), any(Instant.class));
        verify(tokenBlacklistService).revokeAllUserTokensBefore(eq(userId), any(Instant.class), any());
    }

    @Test
    void confirmPasswordResetRejectsUsedToken() {
        String rawToken = "used-reset-token";
        VerificationToken token = new VerificationToken();
        token.setUserId(UUID.randomUUID());
        token.setTokenHash(TokenHashUtil.sha256Hex(rawToken));
        token.setTokenType(VerificationTokenType.PASSWORD_RESET);
        token.setTarget("user@zyntro.com");
        token.setUsed(true);
        token.setExpiresAt(Instant.now().plusSeconds(600));

        when(tokenRepository.findByTokenHashAndTokenType(token.getTokenHash(), VerificationTokenType.PASSWORD_RESET))
                .thenReturn(Optional.of(token));

        assertThatThrownBy(() -> service.confirmPasswordReset(rawToken, "NewPass123!"))
                .isInstanceOf(AppException.class)
                .extracting("errorCode", "status")
                .containsExactly("INVALID_OR_EXPIRED_TOKEN", HttpStatus.BAD_REQUEST);
    }
}
