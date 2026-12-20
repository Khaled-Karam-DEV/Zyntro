package com.zyntro.api.auth.controller;

import com.zyntro.api.auth.dto.AuthResponse;
import com.zyntro.api.auth.dto.OAuthExchangeRequest;
import com.zyntro.api.auth.dto.OAuthProvidersDto;
import com.zyntro.api.auth.service.OAuthService;
import com.zyntro.api.cart.controller.CartCookieHelper;
import com.zyntro.api.cart.service.CartService;
import com.zyntro.api.common.api.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth/oauth")
@RequiredArgsConstructor
public class OAuthController {

    private final OAuthService oAuthService;
    private final AuthCookieHelper cookieHelper;

    @Autowired(required = false)
    private CartService cartService;
    @Autowired(required = false)
    private CartCookieHelper cartCookieHelper;

    @GetMapping("/providers")
    public ApiResponse<OAuthProvidersDto> getProviders() {
        return ApiResponse.ok(oAuthService.getProviders());
    }

    @PostMapping("/exchange")
    public ApiResponse<AuthResponse> exchange(
            @Valid @RequestBody OAuthExchangeRequest request,
            @RequestHeader(value = "X-Auth-Mode", required = false) String authMode,
            HttpServletRequest httpRequest,
            HttpServletResponse response
    ) {
        AuthResponse auth = oAuthService.exchange(request, httpRequest.getRemoteAddr());
        mergeGuestCartIfPresent(httpRequest, response, auth);
        cookieHelper.maybeAttachCookies(authMode, response, auth);
        return ApiResponse.ok(auth);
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
}
