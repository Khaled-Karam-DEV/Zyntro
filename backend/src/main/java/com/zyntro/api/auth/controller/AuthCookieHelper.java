package com.zyntro.api.auth.controller;

import com.zyntro.api.auth.config.JwtProperties;
import com.zyntro.api.auth.dto.AuthResponse;
import com.zyntro.api.auth.dto.RefreshRequest;
import com.zyntro.api.auth.security.JwtAuthenticationFilter;
import com.zyntro.api.cart.controller.CartCookieHelper;
import com.zyntro.api.cart.service.CartService;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import java.time.Duration;

@Component
@RequiredArgsConstructor
public class AuthCookieHelper {

    public static final String REFRESH_COOKIE_NAME = "zyntro_refresh_token";
    public static final String AUTH_MODE_COOKIE = "cookie";

    private final JwtProperties jwtProperties;

    public void maybeAttachCookies(String authMode, HttpServletResponse response, AuthResponse auth) {
        if (AUTH_MODE_COOKIE.equalsIgnoreCase(authMode)) {
            attachCookies(response, auth);
        }
    }

    public void attachCookies(HttpServletResponse response, AuthResponse auth) {
        if (auth == null || auth.accessToken() == null || auth.refreshToken() == null) {
            return;
        }
        response.addHeader(HttpHeaders.SET_COOKIE, buildCookie(
                JwtAuthenticationFilter.ACCESS_COOKIE_NAME,
                auth.accessToken(),
                "/",
                "Lax",
                Duration.ofMillis(jwtProperties.accessTokenExpirationMs())
        ).toString());

        response.addHeader(HttpHeaders.SET_COOKIE, buildCookie(
                REFRESH_COOKIE_NAME,
                auth.refreshToken(),
                "/api/v1/auth",
                "Strict",
                Duration.ofMillis(jwtProperties.refreshTokenExpirationMs())
        ).toString());
    }

    public void clearCookies(HttpServletResponse response) {
        response.addHeader(HttpHeaders.SET_COOKIE, buildCookie(
                JwtAuthenticationFilter.ACCESS_COOKIE_NAME, "", "/", "Lax", Duration.ZERO
        ).toString());
        response.addHeader(HttpHeaders.SET_COOKIE, buildCookie(
                REFRESH_COOKIE_NAME, "", "/api/v1/auth", "Strict", Duration.ZERO
        ).toString());
    }

    public String resolveRefreshToken(RefreshRequest body, HttpServletRequest request) {
        if (body != null && body.refreshToken() != null && !body.refreshToken().isBlank()) {
            return body.refreshToken().trim();
        }
        return findCookieValue(request, REFRESH_COOKIE_NAME);
    }

    public boolean hasRefreshCookie(HttpServletRequest request) {
        return findCookieValue(request, REFRESH_COOKIE_NAME) != null;
    }

    private ResponseCookie buildCookie(String name, String value, String path, String sameSite, Duration maxAge) {
        return ResponseCookie.from(name, value)
                .httpOnly(true)
                .secure(jwtProperties.cookieSecure())
                .sameSite(sameSite)
                .path(path)
                .maxAge(maxAge)
                .build();
    }

    public static String findCookieValue(HttpServletRequest request, String name) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return null;
        }
        for (Cookie cookie : cookies) {
            if (name.equals(cookie.getName()) && cookie.getValue() != null && !cookie.getValue().isBlank()) {
                return cookie.getValue().trim();
            }
        }
        return null;
    }

    public static void mergeGuestCartIfPresent(
            HttpServletRequest request,
            HttpServletResponse response,
            AuthResponse auth,
            CartService cartService,
            CartCookieHelper cartCookieHelper
    ) {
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
}
