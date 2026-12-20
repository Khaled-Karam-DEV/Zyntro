package com.zyntro.api.admin.service;

import com.zyntro.api.admin.dto.AdminDtos.AdminUpdateUserRoleRequest;
import com.zyntro.api.admin.dto.AdminDtos.AdminUserDto;
import com.zyntro.api.auth.config.JwtProperties;
import com.zyntro.api.auth.domain.Role;
import com.zyntro.api.auth.repository.RefreshTokenRepository;
import com.zyntro.api.auth.security.TokenBlacklistService;
import com.zyntro.api.auth.security.ZyntroPrincipal;
import com.zyntro.api.common.exception.AppException;
import com.zyntro.api.user.domain.User;
import com.zyntro.api.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.time.Duration;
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
class AdminUserServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private RefreshTokenRepository refreshTokenRepository;
    @Mock
    private TokenBlacklistService tokenBlacklistService;
    @Mock
    private AdminAuditService adminAuditService;

    private AdminUserService adminUserService;

    @BeforeEach
    void setUp() {
        JwtProperties jwtProps = new JwtProperties("test-secret-key-must-be-long-enough-123456", 900_000L, 2_592_000_000L, 10L, false);
        adminUserService = new AdminUserService(userRepository, refreshTokenRepository, tokenBlacklistService, jwtProps, adminAuditService);
    }

    @Test
    void blocksSelfRoleChange() {
        UUID adminId = UUID.randomUUID();
        User admin = user(adminId, "admin@zyntro.local", Role.SUPER_ADMIN);
        ZyntroPrincipal principal = principal(adminId, Role.SUPER_ADMIN);

        when(userRepository.findByIdAndDeletedFalse(adminId)).thenReturn(Optional.of(admin));

        assertThatThrownBy(() -> adminUserService.updateUserRole(
                adminId, new AdminUpdateUserRoleRequest(Role.SUPPORT, "Testing self demotion"), principal
        ))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> {
                    AppException appEx = (AppException) ex;
                    assertThat(appEx.getErrorCode()).isEqualTo("SELF_ROLE_CHANGE_FORBIDDEN");
                    assertThat(appEx.getStatus()).isEqualTo(HttpStatus.CONFLICT);
                });

        verify(tokenBlacklistService, never()).revokeAllForUser(any(), any());
    }

    @Test
    void blocksDemotingLastActiveSuperAdmin() {
        UUID actorId = UUID.randomUUID();
        UUID targetId = UUID.randomUUID();
        User target = user(targetId, "only-admin@zyntro.local", Role.SUPER_ADMIN);
        ZyntroPrincipal principal = principal(actorId, Role.SUPER_ADMIN);

        when(userRepository.findByIdAndDeletedFalse(targetId)).thenReturn(Optional.of(target));
        when(userRepository.findActiveByRoleForUpdate(Role.SUPER_ADMIN)).thenReturn(List.of(target));

        assertThatThrownBy(() -> adminUserService.updateUserRole(
                targetId, new AdminUpdateUserRoleRequest(Role.CATALOG_MANAGER, "Reorg"), principal
        ))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> {
                    AppException appEx = (AppException) ex;
                    assertThat(appEx.getErrorCode()).isEqualTo("LAST_SUPER_ADMIN");
                    assertThat(appEx.getStatus()).isEqualTo(HttpStatus.CONFLICT);
                });

        verify(userRepository, never()).save(any());
        verify(tokenBlacklistService, never()).revokeAllForUser(any(), any());
    }

    @Test
    void roleChangeRevokesAccessAndRefreshTokensAndLogsAudit() {
        UUID actorId = UUID.randomUUID();
        UUID targetId = UUID.randomUUID();
        User target = user(targetId, "staff@zyntro.local", Role.SUPPORT);
        ZyntroPrincipal principal = principal(actorId, Role.SUPER_ADMIN);

        when(userRepository.findByIdAndDeletedFalse(targetId)).thenReturn(Optional.of(target));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        AdminUserDto result = adminUserService.updateUserRole(
                targetId, new AdminUpdateUserRoleRequest(Role.CATALOG_MANAGER, "Promoted to catalog"), principal
        );

        assertThat(result.role()).isEqualTo(Role.CATALOG_MANAGER);
        verify(tokenBlacklistService).revokeAllForUser(eq(targetId), eq(Duration.ofMillis(900_000L)));
        verify(refreshTokenRepository).revokeAllByUserId(eq(targetId), any(Instant.class));
        verify(adminAuditService).record(
                eq(principal),
                eq("USER_ROLE_CHANGE"),
                eq("USER"),
                eq(targetId.toString()),
                any(),
                any()
        );
    }

    private static User user(UUID id, String email, Role role) {
        User u = new User();
        u.setId(id);
        u.setEmail(email);
        u.setFullName("Test User");
        u.setRole(role);
        u.setDeleted(false);
        return u;
    }

    private static ZyntroPrincipal principal(UUID id, Role role) {
        return new ZyntroPrincipal(id, role, "jti-" + id, Instant.now().plusSeconds(600), Instant.now());
    }
}
