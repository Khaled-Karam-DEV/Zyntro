package com.zyntro.api.verification.controller;

import com.zyntro.api.auth.controller.AuthCookieHelper;
import com.zyntro.api.auth.dto.AuthResponse;
import com.zyntro.api.auth.security.ZyntroPrincipal;
import com.zyntro.api.cart.controller.CartCookieHelper;
import com.zyntro.api.cart.service.CartService;
import com.zyntro.api.common.api.ApiResponse;
import org.springframework.beans.factory.annotation.Autowired;
import com.zyntro.api.user.dto.UserProfileDto;
import com.zyntro.api.verification.dto.ForgotPasswordRequest;
import com.zyntro.api.verification.dto.ResendEmailRequest;
import com.zyntro.api.verification.dto.ResetPasswordRequest;
import com.zyntro.api.verification.dto.SendOtpRequest;
import com.zyntro.api.verification.dto.VerifyEmailRequest;
import com.zyntro.api.verification.dto.VerifyOtpRequest;
import com.zyntro.api.verification.ratelimit.VerificationRateLimiter;
import com.zyntro.api.verification.service.EmailVerificationService;
import com.zyntro.api.verification.service.PasswordResetService;
import com.zyntro.api.verification.service.PhoneOtpService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class VerificationController {

    private final EmailVerificationService emailVerificationService;
    private final PasswordResetService passwordResetService;
    private final PhoneOtpService phoneOtpService;
    private final AuthCookieHelper cookieHelper;
    private final VerificationRateLimiter rateLimiter;

    @Autowired(required = false)
    private CartService cartService;
    @Autowired(required = false)
    private CartCookieHelper cartCookieHelper;

    // --- Public Email & Password Reset Endpoints ---

    @PostMapping("/auth/email/verify")
    public ApiResponse<Void> verifyEmail(@Valid @RequestBody VerifyEmailRequest request) {
        emailVerificationService.verifyEmail(request.token());
        return ApiResponse.ok(null, "Email address verified successfully.");
    }

    @PostMapping("/auth/email/resend")
    public ApiResponse<Void> resendVerificationEmail(
            @Valid @RequestBody ResendEmailRequest request,
            HttpServletRequest httpRequest
    ) {
        rateLimiter.checkIpLimit("email-resend", httpRequest.getRemoteAddr());
        emailVerificationService.resendVerificationByEmail(request.email());
        return ApiResponse.ok(null, "If an unverified account exists for this email, a verification link has been sent.");
    }

    @PostMapping("/auth/password/forgot")
    public ApiResponse<Void> forgotPassword(
            @Valid @RequestBody ForgotPasswordRequest request,
            HttpServletRequest httpRequest
    ) {
        rateLimiter.checkIpLimit("password-forgot", httpRequest.getRemoteAddr());
        passwordResetService.requestPasswordReset(request.email());
        return ApiResponse.ok(null, "If an account exists for this email, a password reset link has been sent.");
    }

    @PostMapping("/auth/password/reset")
    public ApiResponse<Void> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        passwordResetService.confirmPasswordReset(request.token(), request.newPassword());
        return ApiResponse.ok(null, "Password has been reset successfully. Please sign in again.");
    }

    // --- Public Phone OTP Login Endpoints ---

    @PostMapping("/auth/otp/login/send")
    public ApiResponse<Void> sendLoginOtp(
            @Valid @RequestBody SendOtpRequest request,
            HttpServletRequest httpRequest
    ) {
        rateLimiter.checkIpLimit("otp-login", httpRequest.getRemoteAddr());
        phoneOtpService.sendPhoneLoginOtp(request.phone());
        return ApiResponse.ok(null, "If an account exists for this phone number, a verification code has been sent.");
    }

    @PostMapping("/auth/otp/login/verify")
    public ApiResponse<AuthResponse> verifyLoginOtp(
            @Valid @RequestBody VerifyOtpRequest request,
            @RequestHeader(value = "X-Auth-Mode", required = false) String authMode,
            HttpServletRequest httpRequest,
            HttpServletResponse response
    ) {
        AuthResponse auth = phoneOtpService.verifyPhoneLoginOtp(request.phone(), request.code());
        if (cartService != null && cartCookieHelper != null && auth != null && auth.user() != null) {
            String guestToken = cartCookieHelper.resolveGuestToken(httpRequest);
            if (guestToken != null) {
                try {
                    cartService.mergeGuestCartIntoUser(guestToken, auth.user().id(), "en");
                    cartCookieHelper.clearGuestCookie(response);
                } catch (RuntimeException ignored) {
                    // Never block OTP login if Redis cart merge temporarily fails.
                }
            }
        }
        cookieHelper.maybeAttachCookies(authMode, response, auth);
        return ApiResponse.ok(auth);
    }

    // --- Authenticated Verification Endpoints ---

    @PostMapping("/verification/phone/send")
    public ApiResponse<Void> sendPhoneVerificationOtp(
            @AuthenticationPrincipal ZyntroPrincipal principal,
            @Valid @RequestBody SendOtpRequest request
    ) {
        rateLimiter.checkAndConsume("sms-user", principal.userId().toString());
        phoneOtpService.sendPhoneVerificationOtp(principal.userId(), request.phone());
        return ApiResponse.ok(null, "Verification code sent via SMS.");
    }

    @PostMapping("/verification/phone/verify")
    public ApiResponse<UserProfileDto> verifyPhoneOtp(
            @AuthenticationPrincipal ZyntroPrincipal principal,
            @Valid @RequestBody VerifyOtpRequest request
    ) {
        UserProfileDto profile = phoneOtpService.verifyPhoneOtp(principal.userId(), request.phone(), request.code());
        return ApiResponse.ok(profile, "Phone number verified successfully.");
    }

    @PostMapping("/verification/email/resend")
    public ApiResponse<Void> resendAuthenticatedVerificationEmail(@AuthenticationPrincipal ZyntroPrincipal principal) {
        emailVerificationService.resendVerificationForAuthenticatedUser(principal.userId());
        return ApiResponse.ok(null, "Verification email sent.");
    }
}
