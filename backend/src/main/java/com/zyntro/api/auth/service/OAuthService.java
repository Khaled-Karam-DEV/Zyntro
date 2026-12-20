package com.zyntro.api.auth.service;

import com.zyntro.api.auth.config.OAuthProperties;
import com.zyntro.api.auth.domain.OAuthProvider;
import com.zyntro.api.auth.domain.Role;
import com.zyntro.api.auth.domain.UserOAuthLink;
import com.zyntro.api.auth.dto.AuthResponse;
import com.zyntro.api.auth.dto.OAuthExchangeRequest;
import com.zyntro.api.auth.dto.OAuthProvidersDto;
import com.zyntro.api.auth.repository.UserOAuthLinkRepository;
import com.zyntro.api.auth.security.OAuthIdTokenVerifier;
import com.zyntro.api.auth.security.VerifiedOAuthClaims;
import com.zyntro.api.common.exception.AppException;
import com.zyntro.api.common.util.EmailNormalizer;
import com.zyntro.api.user.domain.User;
import com.zyntro.api.user.repository.UserRepository;
import com.zyntro.api.verification.ratelimit.VerificationRateLimiter;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
@RequiredArgsConstructor
public class OAuthService {

    private static final int MAX_FULL_NAME_LENGTH = 150;

    private final OAuthProperties oAuthProperties;
    private final OAuthIdTokenVerifier idTokenVerifier;
    private final UserOAuthLinkRepository userOAuthLinkRepository;
    private final UserRepository userRepository;
    private final AuthService authService;
    private final VerificationRateLimiter rateLimiter;

    public OAuthProvidersDto getProviders() {
        boolean googleEnabled = oAuthProperties.google().isConfigured();
        boolean appleEnabled = oAuthProperties.apple().isConfigured();
        return new OAuthProvidersDto(
                googleEnabled,
                appleEnabled,
                oAuthProperties.google().primaryClientId(),
                oAuthProperties.apple().primaryClientId()
        );
    }

    @Transactional
    public AuthResponse exchange(OAuthExchangeRequest request, String clientIp) {
        rateLimiter.checkIpLimit("oauth", clientIp);

        OAuthProvider provider = request.provider();
        OAuthProperties.ProviderConfig config = provider == OAuthProvider.GOOGLE
                ? oAuthProperties.google()
                : oAuthProperties.apple();

        if (!config.isConfigured()) {
            throw new AppException(
                    "OAUTH_PROVIDER_DISABLED",
                    provider.name() + " sign-in is currently disabled.",
                    HttpStatus.SERVICE_UNAVAILABLE
            );
        }

        VerifiedOAuthClaims claims = idTokenVerifier.verify(provider, request.idToken(), request.nonce());

        Optional<UserOAuthLink> existingLink = userOAuthLinkRepository
                .findByProviderAndProviderUserId(provider, claims.subject());
        if (existingLink.isPresent()) {
            User linkedUser = userRepository.findById(existingLink.get().getUserId())
                    .orElseThrow(() -> new AppException(
                            "OAUTH_ACCOUNT_DELETED",
                            "This account has been deleted.",
                            HttpStatus.FORBIDDEN
                    ));
            assertCustomerAndActive(linkedUser);
            return authService.issueSessionForUser(linkedUser);
        }

        if (claims.email() == null || claims.email().isBlank()) {
            throw new AppException(
                    "OAUTH_TOKEN_INVALID",
                    "Social identity token is missing an email claim.",
                    HttpStatus.UNAUTHORIZED
            );
        }
        if (!claims.emailVerified()) {
            throw new AppException(
                    "OAUTH_EMAIL_UNVERIFIED",
                    "Please verify your email with the identity provider before signing in.",
                    HttpStatus.FORBIDDEN
            );
        }

        String normalizedEmail = EmailNormalizer.normalize(claims.email());
        Optional<User> existingByEmail = userRepository.findByEmailIgnoreCaseAndDeletedFalse(normalizedEmail);

        try {
            User user;
            if (existingByEmail.isPresent()) {
                user = existingByEmail.get();
                if (user.getRole() != Role.CUSTOMER) {
                    throw new AppException(
                            "OAUTH_ADMIN_LINK_FORBIDDEN",
                            "Staff accounts must sign in with email and password.",
                            HttpStatus.FORBIDDEN
                    );
                }
                if (!user.isEmailVerified()) {
                    user.setEmailVerified(true);
                    user = userRepository.saveAndFlush(user);
                }
            } else {
                User created = new User();
                created.setEmail(normalizedEmail);
                created.setEmailVerified(true);
                created.setPasswordHash(null);
                created.setRole(Role.CUSTOMER);
                created.setFullName(resolveDisplayName(request.fullName(), claims.fullName(), normalizedEmail));
                user = userRepository.saveAndFlush(created);
            }

            UserOAuthLink link = new UserOAuthLink();
            link.setUserId(user.getId());
            link.setProvider(provider);
            link.setProviderUserId(claims.subject());
            userOAuthLinkRepository.saveAndFlush(link);

            return authService.issueSessionForUser(user);
        } catch (DataIntegrityViolationException ex) {
            throw new AppException(
                    "OAUTH_LINK_CONFLICT",
                    "This social account is already linked or sign-in conflicted. Please try again.",
                    HttpStatus.CONFLICT
            );
        }
    }

    private void assertCustomerAndActive(User user) {
        if (user.isDeleted()) {
            throw new AppException(
                    "OAUTH_ACCOUNT_DELETED",
                    "This account has been deleted.",
                    HttpStatus.FORBIDDEN
            );
        }
        if (user.getRole() != Role.CUSTOMER) {
            throw new AppException(
                    "OAUTH_ADMIN_LINK_FORBIDDEN",
                    "Staff accounts must sign in with email and password.",
                    HttpStatus.FORBIDDEN
            );
        }
    }

    private String resolveDisplayName(String requestName, String tokenName, String normalizedEmail) {
        String candidate = firstNonBlank(requestName, tokenName);
        if (candidate == null) {
            int atIdx = normalizedEmail.indexOf('@');
            candidate = atIdx > 0 ? normalizedEmail.substring(0, atIdx) : "Zyntro Customer";
        }
        String trimmed = candidate.trim();
        return trimmed.length() > MAX_FULL_NAME_LENGTH
                ? trimmed.substring(0, MAX_FULL_NAME_LENGTH)
                : trimmed;
    }

    private String firstNonBlank(String first, String second) {
        if (first != null && !first.isBlank()) {
            return first;
        }
        if (second != null && !second.isBlank()) {
            return second;
        }
        return null;
    }
}
