package com.zyntro.api.auth.controller;

import com.zyntro.api.auth.dto.AuthResponse;
import com.zyntro.api.auth.dto.LoginRequest;
import com.zyntro.api.auth.dto.RefreshRequest;
import com.zyntro.api.auth.dto.RegisterRequest;
import com.zyntro.api.auth.security.ZyntroPrincipal;
import com.zyntro.api.auth.service.AuthService;
import com.zyntro.api.common.api.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final AuthCookieHelper cookieHelper;

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<AuthResponse> register(
            @Valid @RequestBody RegisterRequest request,
            @RequestHeader(value = "X-Auth-Mode", required = false) String authMode,
            HttpServletResponse response
    ) {
        AuthResponse auth = authService.register(request);
        cookieHelper.maybeAttachCookies(authMode, response, auth);
        return ApiResponse.ok(auth, "Account registered successfully. Please check your email to verify your account.");
    }

    @PostMapping("/login")
    public ApiResponse<AuthResponse> login(
            @Valid @RequestBody LoginRequest request,
            @RequestHeader(value = "X-Auth-Mode", required = false) String authMode,
            HttpServletRequest httpRequest,
            HttpServletResponse response
    ) {
        AuthResponse auth = authService.login(request, extractClientIp(httpRequest));
        cookieHelper.maybeAttachCookies(authMode, response, auth);
        return ApiResponse.ok(auth);
    }

    @PostMapping("/refresh")
    public ApiResponse<AuthResponse> refresh(
            @RequestBody(required = false) RefreshRequest request,
            @RequestHeader(value = "X-Auth-Mode", required = false) String authMode,
            HttpServletRequest httpRequest,
            HttpServletResponse response
    ) {
        String refreshToken = cookieHelper.resolveRefreshToken(request, httpRequest);
        AuthResponse auth = authService.refresh(refreshToken);
        if (AuthCookieHelper.AUTH_MODE_COOKIE.equalsIgnoreCase(authMode)
                || cookieHelper.hasRefreshCookie(httpRequest)) {
            cookieHelper.attachCookies(response, auth);
        }
        return ApiResponse.ok(auth);
    }

    @PostMapping("/logout")
    public ApiResponse<Void> logout(
            @AuthenticationPrincipal ZyntroPrincipal principal,
            @RequestBody(required = false) RefreshRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse response
    ) {
        authService.logout(principal, cookieHelper.resolveRefreshToken(request, httpRequest));
        cookieHelper.clearCookies(response);
        return ApiResponse.ok(null, "Signed out successfully.");
    }

    @PostMapping("/logout-all")
    public ApiResponse<Void> logoutAll(
            @AuthenticationPrincipal ZyntroPrincipal principal,
            HttpServletResponse response
    ) {
        authService.logoutAll(principal);
        cookieHelper.clearCookies(response);
        return ApiResponse.ok(null, "All sessions revoked.");
    }

    private String extractClientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
