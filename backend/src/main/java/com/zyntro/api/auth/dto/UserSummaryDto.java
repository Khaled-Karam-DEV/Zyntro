package com.zyntro.api.auth.dto;

import com.zyntro.api.auth.domain.Role;
import com.zyntro.api.user.domain.User;

import java.util.UUID;

public record UserSummaryDto(
        UUID id,
        String email,
        String phone,
        String fullName,
        Role role,
        boolean emailVerified,
        boolean phoneVerified
) {
    public static UserSummaryDto from(User user) {
        return new UserSummaryDto(
                user.getId(),
                user.getEmail(),
                user.getPhone(),
                user.getFullName(),
                user.getRole(),
                user.isEmailVerified(),
                user.isPhoneVerified()
        );
    }
}
