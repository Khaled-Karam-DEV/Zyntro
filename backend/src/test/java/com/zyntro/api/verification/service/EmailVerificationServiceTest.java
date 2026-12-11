package com.zyntro.api.verification.service;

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
class EmailVerificationServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private VerificationTokenRepository tokenRepository;
    @Mock
    private VerificationRateLimiter rateLimiter;
    @Mock
    private NotificationDispatcher notificationDispatcher;

    private EmailVerificationService service;

    @BeforeEach
    void setUp() {
        VerificationProperties props = new VerificationProperties(
                true,
                new VerificationProperties.Otp(6, 300, 5),
                new VerificationProperties.Token(30),
                new VerificationProperties.RateLimit(60, 3, 15)
        );
        AppProperties appProps = new AppProperties("ZYNTRO", "http://localhost:3000", "zyntro");
        service = new EmailVerificationService(
                userRepository, tokenRepository, rateLimiter, notificationDispatcher, props, appProps
        );
    }

    @Test
    void sendVerificationForNewUserRecordsSendWithoutBlocking() {
        UUID userId = UUID.randomUUID();
        User user = new User();
        user.setId(userId);
        user.setEmail("new@zyntro.com");
        user.setFullName("New User");
        user.setEmailVerified(false);

        service.sendVerificationForNewUser(user);

        verify(rateLimiter).recordSend("email", "new@zyntro.com");
        verify(rateLimiter, never()).checkAndConsume(any(), any());
        verify(tokenRepository).save(any(VerificationToken.class));
        verify(notificationDispatcher).sendVerificationEmailAsync(
                eq("new@zyntro.com"), eq("New User"), any(String.class), eq(30)
        );
    }

    @Test
    void resendVerificationRevokesOldTokensAndSendsHashedLink() {
        UUID userId = UUID.randomUUID();
        User user = new User();
        user.setId(userId);
        user.setEmail("sara@zyntro.com");
        user.setFullName("Sara");
        user.setEmailVerified(false);

        when(userRepository.findByEmailIgnoreCaseAndDeletedFalse("sara@zyntro.com")).thenReturn(Optional.of(user));

        service.resendVerificationByEmail("SARA@ZYNTRO.COM");

        verify(rateLimiter).checkAndConsume("email", "sara@zyntro.com");
        verify(tokenRepository).revokeActiveByUserIdAndType(userId, VerificationTokenType.EMAIL_VERIFICATION);

        ArgumentCaptor<VerificationToken> savedCaptor = ArgumentCaptor.forClass(VerificationToken.class);
        verify(tokenRepository).save(savedCaptor.capture());
        assertThat(savedCaptor.getValue().getTokenHash()).hasSize(64);
        assertThat(savedCaptor.getValue().getTokenType()).isEqualTo(VerificationTokenType.EMAIL_VERIFICATION);

        ArgumentCaptor<String> urlCaptor = ArgumentCaptor.forClass(String.class);
        verify(notificationDispatcher).sendVerificationEmailAsync(
                eq("sara@zyntro.com"), eq("Sara"), urlCaptor.capture(), eq(30)
        );
        assertThat(urlCaptor.getValue()).startsWith("http://localhost:3000/verify-email?token=");
    }

    @Test
    void verifyEmailMarksUserAndTokenUsed() {
        UUID userId = UUID.randomUUID();
        String rawToken = "valid-email-token";

        VerificationToken token = new VerificationToken();
        token.setUserId(userId);
        token.setTokenHash(TokenHashUtil.sha256Hex(rawToken));
        token.setTokenType(VerificationTokenType.EMAIL_VERIFICATION);
        token.setTarget("sara@zyntro.com");
        token.setExpiresAt(Instant.now().plusSeconds(600));

        User user = new User();
        user.setId(userId);
        user.setEmail("sara@zyntro.com");
        user.setEmailVerified(false);

        when(tokenRepository.findByTokenHashAndTokenType(token.getTokenHash(), VerificationTokenType.EMAIL_VERIFICATION))
                .thenReturn(Optional.of(token));
        when(userRepository.findByIdAndDeletedFalse(userId)).thenReturn(Optional.of(user));

        service.verifyEmail(rawToken);

        assertThat(token.isUsed()).isTrue();
        assertThat(token.getUsedAt()).isNotNull();
        assertThat(user.isEmailVerified()).isTrue();
        verify(userRepository).save(user);
        verify(tokenRepository).save(token);
    }

    @Test
    void verifyEmailRejectsExpiredOrReusedToken() {
        String rawToken = "expired-token";
        VerificationToken token = new VerificationToken();
        token.setUserId(UUID.randomUUID());
        token.setTokenHash(TokenHashUtil.sha256Hex(rawToken));
        token.setTokenType(VerificationTokenType.EMAIL_VERIFICATION);
        token.setTarget("sara@zyntro.com");
        token.setExpiresAt(Instant.now().minusSeconds(60));

        when(tokenRepository.findByTokenHashAndTokenType(token.getTokenHash(), VerificationTokenType.EMAIL_VERIFICATION))
                .thenReturn(Optional.of(token));

        assertThatThrownBy(() -> service.verifyEmail(rawToken))
                .isInstanceOf(AppException.class)
                .extracting("errorCode", "status")
                .containsExactly("INVALID_OR_EXPIRED_TOKEN", HttpStatus.BAD_REQUEST);
    }
}
