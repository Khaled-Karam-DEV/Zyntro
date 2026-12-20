package com.zyntro.api.auth;

import com.zyntro.api.auth.config.OAuthProperties;
import com.zyntro.api.auth.domain.OAuthProvider;
import com.zyntro.api.auth.domain.Role;
import com.zyntro.api.auth.domain.UserOAuthLink;
import com.zyntro.api.auth.dto.AuthResponse;
import com.zyntro.api.auth.dto.OAuthExchangeRequest;
import com.zyntro.api.auth.dto.OAuthProvidersDto;
import com.zyntro.api.auth.dto.UserSummaryDto;
import com.zyntro.api.auth.repository.UserOAuthLinkRepository;
import com.zyntro.api.auth.security.OAuthIdTokenVerifier;
import com.zyntro.api.auth.security.VerifiedOAuthClaims;
import com.zyntro.api.auth.service.AuthService;
import com.zyntro.api.auth.service.OAuthService;
import com.zyntro.api.common.exception.AppException;
import com.zyntro.api.user.domain.User;
import com.zyntro.api.user.repository.UserRepository;
import com.zyntro.api.verification.ratelimit.VerificationRateLimiter;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OAuthServiceTest {

    @Mock
    private OAuthIdTokenVerifier verifier;
    @Mock
    private UserOAuthLinkRepository linkRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private AuthService authService;
    @Mock
    private VerificationRateLimiter rateLimiter;

    private OAuthProperties enabledProps() {
        return new OAuthProperties(
                new OAuthProperties.ProviderConfig(true, List.of("g-client"), "https://example.test/g"),
                new OAuthProperties.ProviderConfig(true, List.of("com.zyntro.app"), "https://example.test/a"),
                3600
        );
    }

    private AuthResponse fakeSession(User user) {
        UserSummaryDto summary = new UserSummaryDto(
                user.getId(), user.getEmail(), user.getPhone(), user.getFullName(),
                user.getRole(), user.isEmailVerified(), user.isPhoneVerified()
        );
        return AuthResponse.bearer("acc", "ref", Instant.now().plusSeconds(900), summary);
    }

    @Test
    void getProvidersReturnsDisabledWhenUnconfigured() {
        OAuthProperties disabled = new OAuthProperties(
                new OAuthProperties.ProviderConfig(false, List.of(), null),
                new OAuthProperties.ProviderConfig(false, List.of(), null),
                3600
        );
        OAuthService service = new OAuthService(disabled, verifier, linkRepository, userRepository, authService, rateLimiter);

        OAuthProvidersDto dto = service.getProviders();
        assertThat(dto.googleEnabled()).isFalse();
        assertThat(dto.appleEnabled()).isFalse();
        assertThat(dto.googleClientId()).isNull();
        assertThat(dto.appleServiceId()).isNull();
    }

    @Test
    void exchangeDisabledProviderThrows503() {
        OAuthProperties disabled = new OAuthProperties(
                new OAuthProperties.ProviderConfig(false, List.of(), null),
                new OAuthProperties.ProviderConfig(false, List.of(), null),
                3600
        );
        OAuthService service = new OAuthService(disabled, verifier, linkRepository, userRepository, authService, rateLimiter);

        assertThatThrownBy(() -> service.exchange(new OAuthExchangeRequest(OAuthProvider.GOOGLE, "tok", null, null), "127.0.0.1"))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> {
                    AppException appEx = (AppException) ex;
                    assertThat(appEx.getErrorCode()).isEqualTo("OAUTH_PROVIDER_DISABLED");
                    assertThat(appEx.getStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
                });
    }

    @Test
    void exchangeCreatesNewCustomerAndLinkForVerifiedEmail() {
        OAuthService service = new OAuthService(enabledProps(), verifier, linkRepository, userRepository, authService, rateLimiter);
        when(verifier.verify(OAuthProvider.APPLE, "apple-jwt", "raw-nonce"))
                .thenReturn(new VerifiedOAuthClaims(OAuthProvider.APPLE, "apple-sub-1", "NewBuyer@Example.com", true, null));
        when(linkRepository.findByProviderAndProviderUserId(OAuthProvider.APPLE, "apple-sub-1")).thenReturn(Optional.empty());
        when(userRepository.findByEmailIgnoreCaseAndDeletedFalse("newbuyer@example.com")).thenReturn(Optional.empty());
        when(userRepository.saveAndFlush(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(UUID.randomUUID());
            return u;
        });
        when(authService.issueSessionForUser(any(User.class))).thenAnswer(inv -> fakeSession(inv.getArgument(0)));

        AuthResponse response = service.exchange(
                new OAuthExchangeRequest(OAuthProvider.APPLE, "apple-jwt", "raw-nonce", "Nadia Samir"),
                "127.0.0.1"
        );

        assertThat(response.accessToken()).isEqualTo("acc");
        assertThat(response.user().fullName()).isEqualTo("Nadia Samir");
        assertThat(response.user().email()).isEqualTo("newbuyer@example.com");
        assertThat(response.user().emailVerified()).isTrue();
        ArgumentCaptor<UserOAuthLink> linkCaptor = ArgumentCaptor.forClass(UserOAuthLink.class);
        verify(linkRepository).saveAndFlush(linkCaptor.capture());
        assertThat(linkCaptor.getValue().getProvider()).isEqualTo(OAuthProvider.APPLE);
        assertThat(linkCaptor.getValue().getProviderUserId()).isEqualTo("apple-sub-1");
    }

    @Test
    void exchangeConstraintViolationMapsToConflict409() {
        OAuthService service = new OAuthService(enabledProps(), verifier, linkRepository, userRepository, authService, rateLimiter);
        when(verifier.verify(OAuthProvider.GOOGLE, "race-tok", null))
                .thenReturn(new VerifiedOAuthClaims(OAuthProvider.GOOGLE, "g-race", "race@example.com", true, "Race User"));
        when(linkRepository.findByProviderAndProviderUserId(OAuthProvider.GOOGLE, "g-race")).thenReturn(Optional.empty());
        when(userRepository.findByEmailIgnoreCaseAndDeletedFalse("race@example.com")).thenReturn(Optional.empty());
        when(userRepository.saveAndFlush(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(UUID.randomUUID());
            return u;
        });
        when(linkRepository.saveAndFlush(any(UserOAuthLink.class)))
                .thenThrow(new DataIntegrityViolationException("duplicate key"));

        assertThatThrownBy(() -> service.exchange(new OAuthExchangeRequest(OAuthProvider.GOOGLE, "race-tok", null, null), "127.0.0.1"))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> {
                    AppException appEx = (AppException) ex;
                    assertThat(appEx.getErrorCode()).isEqualTo("OAUTH_LINK_CONFLICT");
                    assertThat(appEx.getStatus()).isEqualTo(HttpStatus.CONFLICT);
                });
    }

    @Test
    void exchangeRejectsUnverifiedEmailAndAdminAutoLinkingAndDeletedUser() {
        OAuthService service = new OAuthService(enabledProps(), verifier, linkRepository, userRepository, authService, rateLimiter);

        when(verifier.verify(OAuthProvider.GOOGLE, "unverified", null))
                .thenReturn(new VerifiedOAuthClaims(OAuthProvider.GOOGLE, "g-1", "u@example.com", false, "User"));
        when(linkRepository.findByProviderAndProviderUserId(OAuthProvider.GOOGLE, "g-1")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.exchange(new OAuthExchangeRequest(OAuthProvider.GOOGLE, "unverified", null, null), "127.0.0.1"))
                .isInstanceOf(AppException.class)
                .extracting("errorCode").isEqualTo("OAUTH_EMAIL_UNVERIFIED");

        User admin = new User();
        admin.setId(UUID.randomUUID());
        admin.setEmail("admin@zyntro.local");
        admin.setRole(Role.SUPER_ADMIN);
        when(verifier.verify(OAuthProvider.GOOGLE, "admin-tok", null))
                .thenReturn(new VerifiedOAuthClaims(OAuthProvider.GOOGLE, "g-2", "admin@zyntro.local", true, "Admin"));
        when(linkRepository.findByProviderAndProviderUserId(OAuthProvider.GOOGLE, "g-2")).thenReturn(Optional.empty());
        when(userRepository.findByEmailIgnoreCaseAndDeletedFalse("admin@zyntro.local")).thenReturn(Optional.of(admin));
        assertThatThrownBy(() -> service.exchange(new OAuthExchangeRequest(OAuthProvider.GOOGLE, "admin-tok", null, null), "127.0.0.1"))
                .isInstanceOf(AppException.class)
                .extracting("errorCode").isEqualTo("OAUTH_ADMIN_LINK_FORBIDDEN");

        User deleted = new User();
        deleted.setId(UUID.randomUUID());
        deleted.setDeleted(true);
        UserOAuthLink link = new UserOAuthLink();
        link.setUserId(deleted.getId());
        when(verifier.verify(OAuthProvider.GOOGLE, "del-tok", null))
                .thenReturn(new VerifiedOAuthClaims(OAuthProvider.GOOGLE, "g-3", null, false, null));
        when(linkRepository.findByProviderAndProviderUserId(OAuthProvider.GOOGLE, "g-3")).thenReturn(Optional.of(link));
        when(userRepository.findById(deleted.getId())).thenReturn(Optional.of(deleted));
        assertThatThrownBy(() -> service.exchange(new OAuthExchangeRequest(OAuthProvider.GOOGLE, "del-tok", null, null), "127.0.0.1"))
                .isInstanceOf(AppException.class)
                .extracting("errorCode").isEqualTo("OAUTH_ACCOUNT_DELETED");
    }

    @Test
    void exchangeExistingLinkLogsInCustomer() {
        OAuthService service = new OAuthService(enabledProps(), verifier, linkRepository, userRepository, authService, rateLimiter);
        User customer = new User();
        customer.setId(UUID.randomUUID());
        customer.setEmail("existing@example.com");
        customer.setFullName("Omar Ali");
        customer.setRole(Role.CUSTOMER);
        customer.setEmailVerified(true);

        UserOAuthLink link = new UserOAuthLink();
        link.setUserId(customer.getId());
        when(verifier.verify(OAuthProvider.GOOGLE, "valid", null))
                .thenReturn(new VerifiedOAuthClaims(OAuthProvider.GOOGLE, "g-existing", "existing@example.com", true, "Omar"));
        when(linkRepository.findByProviderAndProviderUserId(OAuthProvider.GOOGLE, "g-existing")).thenReturn(Optional.of(link));
        when(userRepository.findById(customer.getId())).thenReturn(Optional.of(customer));
        when(authService.issueSessionForUser(customer)).thenReturn(fakeSession(customer));

        AuthResponse res = service.exchange(new OAuthExchangeRequest(OAuthProvider.GOOGLE, "valid", null, null), "127.0.0.1");
        assertThat(res.user().id()).isEqualTo(customer.getId());
    }
}
