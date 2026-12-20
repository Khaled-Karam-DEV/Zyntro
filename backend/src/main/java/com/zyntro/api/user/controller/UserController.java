package com.zyntro.api.user.controller;

import com.zyntro.api.auth.controller.AuthCookieHelper;
import com.zyntro.api.auth.security.ZyntroPrincipal;
import com.zyntro.api.common.api.ApiResponse;
import com.zyntro.api.user.dto.ChangePasswordRequest;
import com.zyntro.api.user.dto.UpdateProfileRequest;
import com.zyntro.api.user.dto.UserProfileDto;
import com.zyntro.api.user.service.UserService;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users/me")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;
    private final ObjectProvider<AuthCookieHelper> cookieHelperProvider;

    @GetMapping
    public ApiResponse<UserProfileDto> getProfile(@AuthenticationPrincipal ZyntroPrincipal principal) {
        return ApiResponse.ok(userService.getProfile(principal.userId()));
    }

    @PatchMapping
    public ApiResponse<UserProfileDto> updateProfile(
            @AuthenticationPrincipal ZyntroPrincipal principal,
            @Valid @RequestBody UpdateProfileRequest request
    ) {
        return ApiResponse.ok(userService.updateProfile(principal.userId(), request));
    }

    @PostMapping("/change-password")
    public ApiResponse<Void> changePassword(
            @AuthenticationPrincipal ZyntroPrincipal principal,
            @Valid @RequestBody ChangePasswordRequest request
    ) {
        userService.changePassword(principal, request);
        return ApiResponse.ok(null, "Password updated. Please sign in again.");
    }

    @DeleteMapping
    public ApiResponse<Void> deleteAccount(
            @AuthenticationPrincipal ZyntroPrincipal principal,
            HttpServletResponse response
    ) {
        userService.deleteAccount(principal);
        AuthCookieHelper cookieHelper = cookieHelperProvider.getIfAvailable();
        if (cookieHelper != null) {
            cookieHelper.clearCookies(response);
        }
        return ApiResponse.ok(null, "Account deleted and personal data anonymized.");
    }
}
