package com.zyntro.api.user.dto;

import com.zyntro.api.auth.domain.Role;
import com.zyntro.api.user.domain.User;

import java.time.Instant;
import java.util.UUID;

public record UserProfileDto(
        UUID id,
        String email,
        String phone,
        String fullName,
        Role role,
        boolean emailVerified,
        boolean phoneVerified,
        Instant createdAt
) {
    public static UserProfileDto from(User user) {
        return new UserProfileDto(
                user.getId(),
                user.getEmail(),
                user.getPhone(),
                user.getFullName(),
                user.getRole(),
                user.isEmailVerified(),
                user.isPhoneVerified(),
                user.getCreatedAt()
        );
    }
}
