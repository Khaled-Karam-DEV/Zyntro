package com.zyntro.api.auth.controller;

import com.zyntro.api.auth.dto.AuthResponse;
import com.zyntro.api.auth.dto.LoginRequest;
import com.zyntro.api.auth.dto.RefreshRequest;
import com.zyntro.api.auth.dto.RegisterRequest;
import com.zyntro.api.auth.security.JwtAuthenticationFilter;
import com.zyntro.api.auth.security.ZyntroPrincipal;
import com.zyntro.api.auth.service.AuthService;
import com.zyntro.api.cart.controller.CartCookieHelper;
import com.zyntro.api.cart.service.CartService;
import com.zyntro.api.common.api.ApiResponse;
import com.zyntro.api.common.exception.AppException;
import com.zyntro.api.verification.ratelimit.VerificationRateLimiter;
import org.springframework.beans.factory.annotation.Autowired;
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
    private final VerificationRateLimiter rateLimiter;

    @Autowired(required = false)
    private CartService cartService;
    @Autowired(required = false)
    private CartCookieHelper cartCookieHelper;

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<AuthResponse> register(
            @Valid @RequestBody RegisterRequest request,
            @RequestHeader(value = "X-Auth-Mode", required = false) String authMode,
            HttpServletRequest httpRequest,
            HttpServletResponse response
    ) {
        rateLimiter.checkIpLimit("register", extractClientIp(httpRequest));
        AuthResponse auth = authService.register(request);
        mergeGuestCartIfPresent(httpRequest, response, auth);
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
        mergeGuestCartIfPresent(httpRequest, response, auth);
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
        boolean hasBodyToken = request != null && request.refreshToken() != null && !request.refreshToken().isBlank();
        if (!hasBodyToken && cookieHelper.hasRefreshCookie(httpRequest)
                && !JwtAuthenticationFilter.CSRF_HEADER_VALUE.equalsIgnoreCase(
                        httpRequest.getHeader(JwtAuthenticationFilter.CSRF_HEADER_NAME))) {
            throw new AppException("CSRF_REQUIRED", "Missing required CSRF header for cookie refresh.", HttpStatus.FORBIDDEN);
        }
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

    private void mergeGuestCartIfPresent(HttpServletRequest request, HttpServletResponse response, AuthResponse auth) {
        if (cartService == null || cartCookieHelper == null || auth == null || auth.user() == null) {
            return;
        }
        String guestToken = cartCookieHelper.resolveGuestToken(request);
        if (guestToken != null) {
            try {
                cartService.mergeGuestCartIntoUser(guestToken, auth.user().id(), "en");
                cartCookieHelper.clearGuestCookie(response);
            } catch (RuntimeException ignored) {
                // Never block authentication if Redis cart merge temporarily fails.
            }
        }
    }

    private String extractClientIp(HttpServletRequest request) {
        return request.getRemoteAddr();
    }
}
