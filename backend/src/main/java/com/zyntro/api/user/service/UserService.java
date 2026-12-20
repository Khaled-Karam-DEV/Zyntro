package com.zyntro.api.user.service;

import com.zyntro.api.auth.config.JwtProperties;
import com.zyntro.api.auth.domain.Role;
import com.zyntro.api.auth.repository.RefreshTokenRepository;
import com.zyntro.api.auth.repository.UserOAuthLinkRepository;
import com.zyntro.api.auth.security.TokenBlacklistService;
import com.zyntro.api.auth.security.ZyntroPrincipal;
import com.zyntro.api.common.exception.AppException;
import com.zyntro.api.common.util.PhoneNormalizer;
import com.zyntro.api.user.domain.User;
import com.zyntro.api.user.dto.ChangePasswordRequest;
import com.zyntro.api.user.dto.UpdateProfileRequest;
import com.zyntro.api.user.dto.UserProfileDto;
import com.zyntro.api.user.repository.AddressRepository;
import com.zyntro.api.user.repository.UserRepository;
import com.zyntro.api.verification.repository.VerificationTokenRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final AddressRepository addressRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final UserOAuthLinkRepository oAuthLinkRepository;
    private final VerificationTokenRepository verificationTokenRepository;
    private final TokenBlacklistService tokenBlacklistService;
    private final JwtProperties jwtProperties;
    private final PasswordEncoder passwordEncoder;

    @Transactional(readOnly = true)
    public UserProfileDto getProfile(UUID userId) {
        return UserProfileDto.from(findActiveUser(userId));
    }

    @Transactional
    public UserProfileDto updateProfile(UUID userId, UpdateProfileRequest request) {
        User user = findActiveUser(userId);
        user.setFullName(request.fullName().trim());

        String normalizedPhone = PhoneNormalizer.normalizeOptional(request.phone());
        if (normalizedPhone != null && !normalizedPhone.equals(user.getPhone())) {
            if (userRepository.existsByPhone(normalizedPhone)) {
                throw new AppException("PHONE_IN_USE", "Phone number is already registered.", HttpStatus.CONFLICT);
            }
            user.setPhone(normalizedPhone);
            user.setPhoneVerified(false);
        }

        return UserProfileDto.from(userRepository.save(user));
    }

    @Transactional
    public void changePassword(ZyntroPrincipal principal, ChangePasswordRequest request) {
        User user = findActiveUser(principal.userId());
        if (user.getPasswordHash() == null
                || !passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new AppException("INVALID_PASSWORD", "Current password is incorrect.", HttpStatus.BAD_REQUEST);
        }

        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        userRepository.save(user);
        invalidateAllSessions(principal);
    }

    @Transactional
    public void deleteAccount(ZyntroPrincipal principal) {
        User user = findActiveUser(principal.userId());
        if (user.getRole() == Role.SUPER_ADMIN) {
            List<User> activeAdmins = userRepository.findActiveByRoleForUpdate(Role.SUPER_ADMIN);
            if (activeAdmins.size() <= 1) {
                throw new AppException(
                        "LAST_SUPER_ADMIN",
                        "Cannot delete the last active super administrator account.",
                        HttpStatus.CONFLICT
                );
            }
        }
        user.anonymizeAndDelete();
        userRepository.save(user);

        addressRepository.deleteAllByUserId(user.getId());
        oAuthLinkRepository.deleteAllByUserId(user.getId());
        verificationTokenRepository.deleteAllByUserId(user.getId());
        invalidateAllSessions(principal);
    }

    private User findActiveUser(UUID userId) {
        return userRepository.findByIdAndDeletedFalse(userId)
                .orElseThrow(() -> new AppException("USER_NOT_FOUND", "User account not found.", HttpStatus.NOT_FOUND));
    }

    private void invalidateAllSessions(ZyntroPrincipal principal) {
        Instant now = Instant.now();
        refreshTokenRepository.revokeAllByUserId(principal.userId(), now);
        tokenBlacklistService.revokeAllUserTokensBefore(
                principal.userId(),
                now,
                Duration.ofMillis(jwtProperties.accessTokenExpirationMs())
        );
        TokenBlacklistService.blacklistPrincipal(tokenBlacklistService, principal, now);
    }
}
