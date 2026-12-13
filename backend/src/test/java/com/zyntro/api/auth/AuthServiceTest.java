package com.zyntro.api.auth;

import com.zyntro.api.auth.config.JwtProperties;
import com.zyntro.api.auth.domain.RefreshToken;
import com.zyntro.api.auth.domain.Role;
import com.zyntro.api.auth.dto.AuthResponse;
import com.zyntro.api.auth.dto.LoginRequest;
import com.zyntro.api.auth.dto.RegisterRequest;
import com.zyntro.api.auth.repository.RefreshTokenRepository;
import com.zyntro.api.auth.security.JwtService;
import com.zyntro.api.auth.security.LoginAttemptService;
import com.zyntro.api.auth.security.TokenBlacklistService;
import com.zyntro.api.auth.security.TokenHashUtil;
import com.zyntro.api.auth.security.ZyntroPrincipal;
import com.zyntro.api.auth.service.AuthService;
import com.zyntro.api.common.exception.AppException;
import com.zyntro.api.user.domain.User;
import com.zyntro.api.user.repository.UserRepository;
import com.zyntro.api.verification.config.VerificationProperties;
import com.zyntro.api.verification.service.EmailVerificationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private RefreshTokenRepository refreshTokenRepository;
    @Mock
    private JwtService jwtService;
    @Mock
    private TokenBlacklistService tokenBlacklistService;
    @Mock
    private LoginAttemptService loginAttemptService;
    @Mock
    private EmailVerificationService emailVerificationService;

    private PasswordEncoder passwordEncoder;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder();
        JwtProperties jwtProperties = new JwtProperties("test-secret", 900_000L, 2_592_000_000L, 10L, false);
        VerificationProperties verificationProperties = new VerificationProperties(
                true,
                new VerificationProperties.Otp(6, 300, 5),
                new VerificationProperties.Token(30),
                new VerificationProperties.RateLimit(60, 3, 15)
        );
        authService = new AuthService(
                userRepository,
                refreshTokenRepository,
                passwordEncoder,
                jwtService,
                jwtProperties,
                tokenBlacklistService,
                loginAttemptService,
                emailVerificationService,
                verificationProperties
        );
    }

    @Test
    void registerPendingVerificationOmitsTokensWhenVerificationRequired() {
        when(userRepository.existsByEmailIgnoreCase("ahmed@zyntro.com")).thenReturn(false);
        when(userRepository.existsByPhone("+201001234567")).thenReturn(false);
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(UUID.randomUUID());
            return u;
        });

        AuthResponse response = authService.register(
                new RegisterRequest("Ahmed Ali", "  AHMED@ZYNTRO.COM ", "+201001234567", "Secret123!")
        );

        assertThat(response.accessToken()).isNull();
        assertThat(response.refreshToken()).isNull();
        assertThat(response.user().email()).isEqualTo("ahmed@zyntro.com");
        assertThat(response.user().role()).isEqualTo(Role.CUSTOMER);
        verify(refreshTokenRepository, never()).save(any(RefreshToken.class));
        verify(emailVerificationService).sendVerificationForNewUser(any(User.class));
    }

    @Test
    void loginUnverifiedEmailThrowsForbiddenEmailNotVerified() {
        User user = new User();
        user.setId(UUID.randomUUID());
        user.setEmail("unverified@zyntro.com");
        user.setPasswordHash(passwordEncoder.encode("Secret123!"));
        user.setEmailVerified(false);
        user.setRole(Role.CUSTOMER);

        when(userRepository.findByEmailIgnoreCaseAndDeletedFalse("unverified@zyntro.com")).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> authService.login(new LoginRequest("unverified@zyntro.com", "Secret123!"), "1.2.3.4"))
                .isInstanceOf(AppException.class)
                .extracting("errorCode", "status")
                .containsExactly("EMAIL_NOT_VERIFIED", HttpStatus.FORBIDDEN);

        verify(loginAttemptService).recordSuccess("unverified@zyntro.com:1.2.3.4");
        verify(loginAttemptService).recordSuccess("unverified@zyntro.com");
    }

    @Test
    void loginVerifiedEmailSucceeds() {
        User user = new User();
        user.setId(UUID.randomUUID());
        user.setEmail("verified@zyntro.com");
        user.setFullName("Verified User");
        user.setPasswordHash(passwordEncoder.encode("Secret123!"));
        user.setEmailVerified(true);
        user.setRole(Role.CUSTOMER);

        when(userRepository.findByEmailIgnoreCaseAndDeletedFalse("verified@zyntro.com")).thenReturn(Optional.of(user));
        when(jwtService.generateAccessToken(user.getId(), Role.CUSTOMER))
                .thenReturn(new JwtService.GeneratedToken("access-jwt", "jti-login", Instant.now().plusSeconds(900)));

        AuthResponse response = authService.login(new LoginRequest("verified@zyntro.com", "Secret123!"), "1.2.3.4");
        assertThat(response.accessToken()).isEqualTo("access-jwt");
        verify(loginAttemptService).recordSuccess("verified@zyntro.com:1.2.3.4");
        verify(loginAttemptService).recordSuccess("verified@zyntro.com");
    }

    @Test
    void registerDuplicateEmailThrowsConflict() {
        when(userRepository.existsByEmailIgnoreCase("taken@zyntro.com")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(
                new RegisterRequest("Test", "taken@zyntro.com", null, "Secret123!")
        ))
                .isInstanceOf(AppException.class)
                .extracting("errorCode", "status")
                .containsExactly("EMAIL_IN_USE", HttpStatus.CONFLICT);
    }

    @Test
    void loginRecordsFailureAndEnforcesLockout() {
        when(userRepository.findByEmailIgnoreCaseAndDeletedFalse("user@zyntro.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.login(new LoginRequest("user@zyntro.com", "wrong"), "1.2.3.4"))
                .isInstanceOf(AppException.class)
                .extracting("errorCode", "status")
                .containsExactly("INVALID_CREDENTIALS", HttpStatus.UNAUTHORIZED);

        verify(loginAttemptService).recordFailure("user@zyntro.com:1.2.3.4");
        verify(loginAttemptService).recordFailure("user@zyntro.com");

        doThrow(new AppException("ACCOUNT_LOCKED", "Locked", HttpStatus.TOO_MANY_REQUESTS))
                .when(loginAttemptService).assertNotLocked("user@zyntro.com:1.2.3.4");

        assertThatThrownBy(() -> authService.login(new LoginRequest("user@zyntro.com", "wrong"), "1.2.3.4"))
                .isInstanceOf(AppException.class)
                .extracting("errorCode", "status")
                .containsExactly("ACCOUNT_LOCKED", HttpStatus.TOO_MANY_REQUESTS);

        doNothing().when(loginAttemptService).assertNotLocked("user@zyntro.com:5.6.7.8");
        doThrow(new AppException("ACCOUNT_LOCKED", "Locked", HttpStatus.TOO_MANY_REQUESTS))
                .when(loginAttemptService).assertNotLocked("user@zyntro.com");

        assertThatThrownBy(() -> authService.login(new LoginRequest("user@zyntro.com", "wrong"), "5.6.7.8"))
                .isInstanceOf(AppException.class)
                .extracting("errorCode", "status")
                .containsExactly("ACCOUNT_LOCKED", HttpStatus.TOO_MANY_REQUESTS);
    }

    @Test
    void refreshRotatesTokenInSameFamily() {
        UUID userId = UUID.randomUUID();
        UUID familyId = UUID.randomUUID();
        String rawRefresh = "raw-refresh-token-1";

        RefreshToken existing = new RefreshToken();
        existing.setUserId(userId);
        existing.setFamilyId(familyId);
        existing.setTokenHash(TokenHashUtil.sha256Hex(rawRefresh));
        existing.setExpiresAt(Instant.now().plusSeconds(3600));

        User user = new User();
        user.setId(userId);
        user.setEmail("user@zyntro.com");
        user.setFullName("User");
        user.setEmailVerified(true);
        user.setRole(Role.CUSTOMER);

        when(refreshTokenRepository.findByTokenHash(existing.getTokenHash())).thenReturn(Optional.of(existing));
        when(userRepository.findByIdAndDeletedFalse(userId)).thenReturn(Optional.of(user));
        when(jwtService.generateAccessToken(userId, Role.CUSTOMER))
                .thenReturn(new JwtService.GeneratedToken("new-access", "jti-2", Instant.now().plusSeconds(900)));

        AuthResponse response = authService.refresh(rawRefresh);

        assertThat(existing.isRevoked()).isTrue();
        assertThat(existing.getReplacedByHash()).isNotBlank();
        assertThat(response.accessToken()).isEqualTo("new-access");
        assertThat(response.refreshToken()).isNotEqualTo(rawRefresh);
    }

    @Test
    void refreshReuseOutsideGraceWindowRevokesEntireFamily() {
        UUID userId = UUID.randomUUID();
        UUID familyId = UUID.randomUUID();
        String rawRefresh = "reused-token";

        RefreshToken existing = new RefreshToken();
        existing.setUserId(userId);
        existing.setFamilyId(familyId);
        existing.setTokenHash(TokenHashUtil.sha256Hex(rawRefresh));
        existing.setExpiresAt(Instant.now().plusSeconds(3600));
        existing.setRevoked(true);
        existing.setRevokedAt(Instant.now().minusSeconds(60));
        existing.setReplacedByHash("some-other-hash");

        when(refreshTokenRepository.findByTokenHash(existing.getTokenHash())).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> authService.refresh(rawRefresh))
                .isInstanceOf(AppException.class)
                .extracting("errorCode", "status")
                .containsExactly("REFRESH_TOKEN_REUSED", HttpStatus.UNAUTHORIZED);

        verify(refreshTokenRepository).revokeFamilyByFamilyId(eq(familyId), any(Instant.class));
    }

    @Test
    void refreshReuseWithinGraceWindowDoesNotRevokeFamily() {
        UUID userId = UUID.randomUUID();
        UUID familyId = UUID.randomUUID();
        String rawRefresh = "concurrent-refresh";

        RefreshToken existing = new RefreshToken();
        existing.setUserId(userId);
        existing.setFamilyId(familyId);
        existing.setTokenHash(TokenHashUtil.sha256Hex(rawRefresh));
        existing.setExpiresAt(Instant.now().plusSeconds(3600));
        existing.setRevoked(true);
        existing.setRevokedAt(Instant.now().minusSeconds(2));
        existing.setReplacedByHash("already-rotated-hash");

        User user = new User();
        user.setId(userId);
        user.setEmail("user@zyntro.com");
        user.setFullName("User");
        user.setEmailVerified(true);
        user.setRole(Role.CUSTOMER);

        when(refreshTokenRepository.findByTokenHash(existing.getTokenHash())).thenReturn(Optional.of(existing));
        when(userRepository.findByIdAndDeletedFalse(userId)).thenReturn(Optional.of(user));
        when(jwtService.generateAccessToken(userId, Role.CUSTOMER))
                .thenReturn(new JwtService.GeneratedToken("grace-access", "jti-3", Instant.now().plusSeconds(900)));

        AuthResponse response = authService.refresh(rawRefresh);

        assertThat(response.accessToken()).isEqualTo("grace-access");
        verify(refreshTokenRepository, never()).revokeFamilyByFamilyId(any(), any());
    }

    @Test
    void refreshRejectsUnverifiedUserWhenVerificationRequired() {
        UUID userId = UUID.randomUUID();
        String rawRefresh = "unverified-refresh";
        RefreshToken existing = new RefreshToken();
        existing.setUserId(userId);
        existing.setFamilyId(UUID.randomUUID());
        existing.setTokenHash(TokenHashUtil.sha256Hex(rawRefresh));
        existing.setExpiresAt(Instant.now().plusSeconds(3600));

        User user = new User();
        user.setId(userId);
        user.setEmail("unverified@zyntro.com");
        user.setEmailVerified(false);
        user.setRole(Role.CUSTOMER);

        when(refreshTokenRepository.findByTokenHash(existing.getTokenHash())).thenReturn(Optional.of(existing));
        when(userRepository.findByIdAndDeletedFalse(userId)).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> authService.refresh(rawRefresh))
                .isInstanceOf(AppException.class)
                .extracting("errorCode", "status")
                .containsExactly("EMAIL_NOT_VERIFIED", HttpStatus.FORBIDDEN);
    }

    @Test
    void logoutBlacklistsAccessTokenAndRevokesFamily() {
        UUID userId = UUID.randomUUID();
        UUID familyId = UUID.randomUUID();
        String rawRefresh = "session-refresh";
        RefreshToken token = new RefreshToken();
        token.setUserId(userId);
        token.setFamilyId(familyId);
        token.setTokenHash(TokenHashUtil.sha256Hex(rawRefresh));

        when(refreshTokenRepository.findByTokenHash(token.getTokenHash())).thenReturn(Optional.of(token));

        ZyntroPrincipal principal = new ZyntroPrincipal(userId, Role.CUSTOMER, "jti-logout", Instant.now().plusSeconds(300));
        authService.logout(principal, rawRefresh);

        verify(tokenBlacklistService).blacklist(eq("jti-logout"), any(Duration.class));
        verify(refreshTokenRepository).revokeFamilyByFamilyId(eq(familyId), any(Instant.class));
    }
}
