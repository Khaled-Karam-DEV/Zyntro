package com.zyntro.api.user;

import com.zyntro.api.auth.config.JwtProperties;
import com.zyntro.api.auth.domain.Role;
import com.zyntro.api.auth.repository.RefreshTokenRepository;
import com.zyntro.api.auth.repository.UserOAuthLinkRepository;
import com.zyntro.api.auth.security.TokenBlacklistService;
import com.zyntro.api.auth.security.ZyntroPrincipal;
import com.zyntro.api.common.exception.AppException;
import com.zyntro.api.user.domain.User;
import com.zyntro.api.user.repository.AddressRepository;
import com.zyntro.api.user.repository.UserRepository;
import com.zyntro.api.user.service.UserService;
import com.zyntro.api.verification.repository.VerificationTokenRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.util.List;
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
class UserServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private AddressRepository addressRepository;
    @Mock
    private RefreshTokenRepository refreshTokenRepository;
    @Mock
    private UserOAuthLinkRepository oAuthLinkRepository;
    @Mock
    private VerificationTokenRepository verificationTokenRepository;
    @Mock
    private TokenBlacklistService tokenBlacklistService;
    @Mock
    private PasswordEncoder passwordEncoder;

    private UserService service() {
        JwtProperties jwtProps = new JwtProperties("test-secret-0123456789abcdef0123456789", 900_000L, 2_592_000_000L, 10L, false);
        return new UserService(
                userRepository,
                addressRepository,
                refreshTokenRepository,
                oAuthLinkRepository,
                verificationTokenRepository,
                tokenBlacklistService,
                jwtProps,
                passwordEncoder
        );
    }

    @Test
    void deleteAccountAnonymizesCustomerAndRevokesSessions() {
        UUID userId = UUID.randomUUID();
        User customer = new User();
        customer.setId(userId);
        customer.setFullName("Youssef");
        customer.setEmail("youssef@example.com");
        customer.setRole(Role.CUSTOMER);
        customer.setEmailVerified(true);

        ZyntroPrincipal principal = new ZyntroPrincipal(userId, Role.CUSTOMER, "jti-1", Instant.now().plusSeconds(300));
        when(userRepository.findByIdAndDeletedFalse(userId)).thenReturn(Optional.of(customer));

        service().deleteAccount(principal);

        assertThat(customer.isDeleted()).isTrue();
        assertThat(customer.getEmail()).isNull();
        assertThat(customer.getFullName()).isEqualTo("Deleted User");
        verify(addressRepository).deleteAllByUserId(userId);
        verify(oAuthLinkRepository).deleteAllByUserId(userId);
        verify(verificationTokenRepository).deleteAllByUserId(userId);
        verify(refreshTokenRepository).revokeAllByUserId(eq(userId), any(Instant.class));
        verify(tokenBlacklistService).revokeAllUserTokensBefore(eq(userId), any(Instant.class), any());
    }

    @Test
    void deleteAccountBlocksLastSuperAdmin() {
        UUID adminId = UUID.randomUUID();
        User admin = new User();
        admin.setId(adminId);
        admin.setEmail("admin@zyntro.local");
        admin.setRole(Role.SUPER_ADMIN);

        ZyntroPrincipal principal = new ZyntroPrincipal(adminId, Role.SUPER_ADMIN, "jti-2", Instant.now().plusSeconds(300));
        when(userRepository.findByIdAndDeletedFalse(adminId)).thenReturn(Optional.of(admin));
        when(userRepository.findActiveByRoleForUpdate(Role.SUPER_ADMIN)).thenReturn(List.of(admin));

        assertThatThrownBy(() -> service().deleteAccount(principal))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> {
                    AppException appEx = (AppException) ex;
                    assertThat(appEx.getErrorCode()).isEqualTo("LAST_SUPER_ADMIN");
                    assertThat(appEx.getStatus()).isEqualTo(HttpStatus.CONFLICT);
                });

        verify(userRepository, never()).save(any());
        verify(addressRepository, never()).deleteAllByUserId(any());
    }
}
