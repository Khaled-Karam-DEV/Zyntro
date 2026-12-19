package com.zyntro.api.cart.controller;

import com.zyntro.api.auth.config.JwtProperties;
import com.zyntro.api.auth.controller.AuthCookieHelper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class CartCookieHelper {

    public static final String GUEST_CART_COOKIE = "zyntro_guest_cart";
    public static final String GUEST_CART_HEADER = "X-Guest-Cart-Token";
    private static final Duration COOKIE_MAX_AGE = Duration.ofDays(14);

    private final JwtProperties jwtProperties;

    public String resolveGuestToken(HttpServletRequest request) {
        if (request == null) {
            return null;
        }
        String headerVal = request.getHeader(GUEST_CART_HEADER);
        String validHeader = parseUuidOrNull(headerVal);
        if (validHeader != null) {
            return validHeader;
        }
        String cookieVal = AuthCookieHelper.findCookieValue(request, GUEST_CART_COOKIE);
        return parseUuidOrNull(cookieVal);
    }

    public String getOrCreateGuestToken(HttpServletRequest request, HttpServletResponse response) {
        String existing = resolveGuestToken(request);
        if (existing != null) {
            return existing;
        }
        String generated = UUID.randomUUID().toString();
        attachGuestCookie(response, generated);
        response.setHeader(GUEST_CART_HEADER, generated);
        return generated;
    }

    public void attachGuestCookie(HttpServletResponse response, String token) {
        ResponseCookie cookie = ResponseCookie.from(GUEST_CART_COOKIE, token)
                .httpOnly(true)
                .secure(jwtProperties.cookieSecure())
                .sameSite("Lax")
                .path("/")
                .maxAge(COOKIE_MAX_AGE)
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }

    public void clearGuestCookie(HttpServletResponse response) {
        ResponseCookie cookie = ResponseCookie.from(GUEST_CART_COOKIE, "")
                .httpOnly(true)
                .secure(jwtProperties.cookieSecure())
                .sameSite("Lax")
                .path("/")
                .maxAge(0)
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }

    public static String parseUuidOrNull(String raw) {
        if (raw == null || raw.isBlank() || raw.length() > 64) {
            return null;
        }
        try {
            return UUID.fromString(raw.trim()).toString();
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }
}
