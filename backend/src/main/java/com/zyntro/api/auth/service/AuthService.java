package com.zyntro.api.auth.service;

import com.zyntro.api.auth.config.JwtProperties;
import com.zyntro.api.auth.domain.RefreshToken;
import com.zyntro.api.auth.domain.Role;
import com.zyntro.api.auth.dto.AuthResponse;
import com.zyntro.api.auth.dto.LoginRequest;
import com.zyntro.api.auth.dto.RegisterRequest;
import com.zyntro.api.auth.dto.UserSummaryDto;
import com.zyntro.api.auth.repository.RefreshTokenRepository;
import com.zyntro.api.auth.security.JwtService;
import com.zyntro.api.auth.security.LoginAttemptService;
import com.zyntro.api.auth.security.TokenBlacklistService;
import com.zyntro.api.auth.security.TokenHashUtil;
import com.zyntro.api.auth.security.ZyntroPrincipal;
import com.zyntro.api.common.exception.AppException;
import com.zyntro.api.common.util.EmailNormalizer;
import com.zyntro.api.common.util.PhoneNormalizer;
import com.zyntro.api.user.domain.User;
import com.zyntro.api.user.repository.UserRepository;
import com.zyntro.api.verification.config.VerificationProperties;
import com.zyntro.api.verification.service.EmailVerificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final JwtProperties jwtProperties;
    private final TokenBlacklistService tokenBlacklistService;
    private final LoginAttemptService loginAttemptService;
    private final EmailVerificationService emailVerificationService;
    private final VerificationProperties verificationProperties;

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String normalizedEmail = EmailNormalizer.normalize(request.email());
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new AppException("EMAIL_IN_USE", "An account with this email already exists.", HttpStatus.CONFLICT);
        }

        String normalizedPhone = PhoneNormalizer.normalizeOptional(request.phone());
        if (normalizedPhone != null && userRepository.existsByPhone(normalizedPhone)) {
            throw new AppException("PHONE_IN_USE", "An account with this phone number already exists.", HttpStatus.CONFLICT);
        }

        User user = new User();
        user.setFullName(request.fullName().trim());
        user.setEmail(normalizedEmail);
        user.setPhone(normalizedPhone);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setRole(Role.CUSTOMER);

        User savedUser = userRepository.save(user);
        emailVerificationService.sendVerificationForNewUser(savedUser);
        if (verificationProperties.requireEmailVerificationOnLogin() && !savedUser.isEmailVerified()) {
            return AuthResponse.pendingVerification(UserSummaryDto.from(savedUser));
        }
        return issueTokenPair(savedUser, UUID.randomUUID());
    }

    @Transactional
    public AuthResponse login(LoginRequest request, String clientIp) {
        String normalizedEmail = EmailNormalizer.normalize(request.email());
        String attemptKey = normalizedEmail + ":" + (clientIp == null ? "unknown" : clientIp);

        loginAttemptService.assertNotLocked(attemptKey);
        loginAttemptService.assertNotLocked(normalizedEmail);

        User user = userRepository.findByEmailIgnoreCaseAndDeletedFalse(normalizedEmail).orElse(null);
        if (user == null
                || user.getPasswordHash() == null
                || !passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            loginAttemptService.recordFailure(attemptKey);
            loginAttemptService.recordFailure(normalizedEmail);
            throw new AppException("INVALID_CREDENTIALS", "Invalid email or password.", HttpStatus.UNAUTHORIZED);
        }

        loginAttemptService.recordSuccess(attemptKey);
        loginAttemptService.recordSuccess(normalizedEmail);
        if (verificationProperties.requireEmailVerificationOnLogin() && !user.isEmailVerified()) {
            throw new AppException(
                    "EMAIL_NOT_VERIFIED",
                    "Please verify your email address before signing in. You can request a new verification email.",
                    HttpStatus.FORBIDDEN
            );
        }
        return issueTokenPair(user, UUID.randomUUID());
    }

    @Transactional
    public AuthResponse issueSessionForUser(User user) {
        return issueTokenPair(user, UUID.randomUUID());
    }

    @Transactional(noRollbackFor = AppException.class)
    public AuthResponse refresh(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            throw new AppException("INVALID_REFRESH_TOKEN", "Refresh token is required.", HttpStatus.BAD_REQUEST);
        }

        String incomingHash = TokenHashUtil.sha256Hex(rawRefreshToken);
        RefreshToken existing = refreshTokenRepository.findByTokenHash(incomingHash)
                .orElseThrow(() -> new AppException("INVALID_REFRESH_TOKEN", "Invalid refresh token.", HttpStatus.UNAUTHORIZED));

        if (existing.isExpired()) {
            throw new AppException("REFRESH_TOKEN_EXPIRED", "Refresh token has expired. Please sign in again.", HttpStatus.UNAUTHORIZED);
        }

        if (existing.isRevoked()) {
            if (isWithinGraceWindow(existing)) {
                User user = findActiveUserOrThrow(existing.getUserId());
                return issueTokenPair(user, existing.getFamilyId());
            }
            refreshTokenRepository.revokeFamilyByFamilyId(existing.getFamilyId(), Instant.now());
            throw new AppException("REFRESH_TOKEN_REUSED", "Refresh token reuse detected. Session revoked.", HttpStatus.UNAUTHORIZED);
        }

        User user = findActiveUserOrThrow(existing.getUserId());
        if (verificationProperties.requireEmailVerificationOnLogin() && !user.isEmailVerified()) {
            throw new AppException(
                    "EMAIL_NOT_VERIFIED",
                    "Please verify your email address before signing in. You can request a new verification email.",
                    HttpStatus.FORBIDDEN
            );
        }
        String newRawRefresh = TokenHashUtil.generateOpaqueToken();
        String newHash = TokenHashUtil.sha256Hex(newRawRefresh);
        existing.revoke(newHash);
        refreshTokenRepository.save(existing);

        return persistAndBuildAuthResponse(user, existing.getFamilyId(), newRawRefresh, newHash);
    }

    @Transactional
    public void logout(ZyntroPrincipal principal, String rawRefreshToken) {
        blacklistAccessToken(principal);
        if (rawRefreshToken != null && !rawRefreshToken.isBlank()) {
            String tokenHash = TokenHashUtil.sha256Hex(rawRefreshToken);
            refreshTokenRepository.findByTokenHash(tokenHash)
                    .filter(rt -> rt.getUserId().equals(principal.userId()))
                    .ifPresent(rt -> refreshTokenRepository.revokeFamilyByFamilyId(rt.getFamilyId(), Instant.now()));
        }
    }

    @Transactional
    public void logoutAll(ZyntroPrincipal principal) {
        blacklistAccessToken(principal);
        tokenBlacklistService.revokeAllUserTokensBefore(
                principal.userId(),
                Instant.now(),
                Duration.ofMillis(jwtProperties.accessTokenExpirationMs())
        );
        refreshTokenRepository.revokeAllByUserId(principal.userId(), Instant.now());
    }

    private AuthResponse issueTokenPair(User user, UUID familyId) {
        String rawRefresh = TokenHashUtil.generateOpaqueToken();
        String refreshHash = TokenHashUtil.sha256Hex(rawRefresh);
        return persistAndBuildAuthResponse(user, familyId, rawRefresh, refreshHash);
    }

    private AuthResponse persistAndBuildAuthResponse(
            User user,
            UUID familyId,
            String rawRefresh,
            String refreshHash
    ) {
        RefreshToken refreshEntity = new RefreshToken();
        refreshEntity.setUserId(user.getId());
        refreshEntity.setTokenHash(refreshHash);
        refreshEntity.setFamilyId(familyId);
        refreshEntity.setExpiresAt(Instant.now().plusMillis(jwtProperties.refreshTokenExpirationMs()));
        refreshTokenRepository.save(refreshEntity);

        JwtService.GeneratedToken accessToken = jwtService.generateAccessToken(user.getId(), user.getRole());
        return AuthResponse.bearer(
                accessToken.token(),
                rawRefresh,
                accessToken.expiresAt(),
                UserSummaryDto.from(user)
        );
    }

    private boolean isWithinGraceWindow(RefreshToken token) {
        if (token.getRevokedAt() == null || token.getReplacedByHash() == null) {
            return false;
        }
        long elapsedSeconds = Duration.between(token.getRevokedAt(), Instant.now()).getSeconds();
        return elapsedSeconds >= 0 && elapsedSeconds <= jwtProperties.rotationGraceWindowSeconds();
    }

    private User findActiveUserOrThrow(UUID userId) {
        return userRepository.findByIdAndDeletedFalse(userId)
                .orElseThrow(() -> new AppException("UNAUTHORIZED", "User account is no longer active.", HttpStatus.UNAUTHORIZED));
    }

    private void blacklistAccessToken(ZyntroPrincipal principal) {
        if (principal != null && principal.jti() != null && principal.expiresAt() != null) {
            Duration remainingTtl = Duration.between(Instant.now(), principal.expiresAt());
            if (!remainingTtl.isNegative() && !remainingTtl.isZero()) {
                tokenBlacklistService.blacklist(principal.jti(), remainingTtl);
            }
        }
    }
}
