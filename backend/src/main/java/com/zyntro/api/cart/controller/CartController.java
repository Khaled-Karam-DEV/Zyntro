package com.zyntro.api.cart.controller;

import com.zyntro.api.auth.controller.AuthCookieHelper;
import com.zyntro.api.auth.security.JwtAuthenticationFilter;
import com.zyntro.api.auth.security.ZyntroPrincipal;
import com.zyntro.api.cart.dto.CartDtos.AddCartItemRequest;
import com.zyntro.api.cart.dto.CartDtos.ApplyCouponRequest;
import com.zyntro.api.cart.dto.CartDtos.CartDto;
import com.zyntro.api.cart.dto.CartDtos.UpdateCartItemRequest;
import com.zyntro.api.cart.ratelimit.CartRateLimiter;
import com.zyntro.api.cart.service.CartService;
import com.zyntro.api.common.api.ApiResponse;
import com.zyntro.api.common.exception.AppException;
import com.zyntro.api.delivery.domain.FulfillmentType;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/cart")
@RequiredArgsConstructor
public class CartController {

    private final CartService cartService;
    private final CartCookieHelper cartCookieHelper;

    @Autowired(required = false)
    private CartRateLimiter cartRateLimiter;

    @GetMapping
    public ApiResponse<CartDto> getCart(
            @AuthenticationPrincipal ZyntroPrincipal principal,
            @RequestParam(defaultValue = "en") String locale,
            @RequestParam(required = false) UUID zoneId,
            @RequestParam(required = false) UUID pickupBranchId,
            @RequestParam(defaultValue = "HOME_DELIVERY") FulfillmentType fulfillmentType,
            HttpServletRequest request
    ) {
        UUID userId = principal != null ? principal.userId() : null;
        String guestToken = userId == null ? cartCookieHelper.resolveGuestToken(request) : null;
        return ApiResponse.ok(cartService.getCart(userId, guestToken, locale, zoneId, pickupBranchId, fulfillmentType));
    }

    @PostMapping("/items")
    public ApiResponse<CartDto> addItem(
            @AuthenticationPrincipal ZyntroPrincipal principal,
            @Valid @RequestBody AddCartItemRequest body,
            @RequestParam(defaultValue = "en") String locale,
            @RequestParam(required = false) UUID zoneId,
            HttpServletRequest request,
            HttpServletResponse response
    ) {
        UUID userId = principal != null ? principal.userId() : null;
        guardAnonymousCartMutation(userId, request);
        String guestToken = userId == null ? cartCookieHelper.getOrCreateGuestToken(request, response) : null;
        return ApiResponse.ok(cartService.addItem(userId, guestToken, body.sku(), body.quantity(), locale, zoneId));
    }

    @PatchMapping("/items/{sku}")
    public ApiResponse<CartDto> updateItem(
            @AuthenticationPrincipal ZyntroPrincipal principal,
            @PathVariable String sku,
            @Valid @RequestBody UpdateCartItemRequest body,
            @RequestParam(defaultValue = "en") String locale,
            @RequestParam(required = false) UUID zoneId,
            HttpServletRequest request
    ) {
        UUID userId = principal != null ? principal.userId() : null;
        guardAnonymousCartMutation(userId, request);
        String guestToken = userId == null ? cartCookieHelper.resolveGuestToken(request) : null;
        return ApiResponse.ok(cartService.updateItemQuantity(userId, guestToken, sku, body.quantity(), locale, zoneId));
    }

    @DeleteMapping("/items/{sku}")
    public ApiResponse<CartDto> removeItem(
            @AuthenticationPrincipal ZyntroPrincipal principal,
            @PathVariable String sku,
            @RequestParam(defaultValue = "en") String locale,
            @RequestParam(required = false) UUID zoneId,
            HttpServletRequest request
    ) {
        UUID userId = principal != null ? principal.userId() : null;
        guardAnonymousCartMutation(userId, request);
        String guestToken = userId == null ? cartCookieHelper.resolveGuestToken(request) : null;
        return ApiResponse.ok(cartService.removeItem(userId, guestToken, sku, locale, zoneId));
    }

    @DeleteMapping
    public ApiResponse<CartDto> clearCart(
            @AuthenticationPrincipal ZyntroPrincipal principal,
            @RequestParam(defaultValue = "en") String locale,
            HttpServletRequest request
    ) {
        UUID userId = principal != null ? principal.userId() : null;
        guardAnonymousCartMutation(userId, request);
        String guestToken = userId == null ? cartCookieHelper.resolveGuestToken(request) : null;
        return ApiResponse.ok(cartService.clearCart(userId, guestToken, locale));
    }

    @PostMapping("/coupon")
    public ApiResponse<CartDto> applyCoupon(
            @AuthenticationPrincipal ZyntroPrincipal principal,
            @Valid @RequestBody ApplyCouponRequest body,
            @RequestParam(defaultValue = "en") String locale,
            @RequestParam(required = false) UUID zoneId,
            HttpServletRequest request
    ) {
        UUID userId = principal != null ? principal.userId() : null;
        guardAnonymousCartMutation(userId, request);
        String guestToken = userId == null ? cartCookieHelper.resolveGuestToken(request) : null;
        return ApiResponse.ok(cartService.applyCoupon(userId, guestToken, body.code(), locale, zoneId));
    }

    @DeleteMapping("/coupon")
    public ApiResponse<CartDto> removeCoupon(
            @AuthenticationPrincipal ZyntroPrincipal principal,
            @RequestParam(defaultValue = "en") String locale,
            @RequestParam(required = false) UUID zoneId,
            HttpServletRequest request
    ) {
        UUID userId = principal != null ? principal.userId() : null;
        guardAnonymousCartMutation(userId, request);
        String guestToken = userId == null ? cartCookieHelper.resolveGuestToken(request) : null;
        return ApiResponse.ok(cartService.removeCoupon(userId, guestToken, locale, zoneId));
    }

    private void guardAnonymousCartMutation(UUID userId, HttpServletRequest request) {
        if (userId != null) {
            return;
        }
        boolean hasHeaderToken = request.getHeader(CartCookieHelper.GUEST_CART_HEADER) != null
                && !request.getHeader(CartCookieHelper.GUEST_CART_HEADER).isBlank();
        boolean hasCookieToken = AuthCookieHelper.findCookieValue(request, CartCookieHelper.GUEST_CART_COOKIE) != null;
        if (!hasHeaderToken && hasCookieToken
                && !JwtAuthenticationFilter.CSRF_HEADER_VALUE.equalsIgnoreCase(
                        request.getHeader(JwtAuthenticationFilter.CSRF_HEADER_NAME))) {
            throw new AppException(
                    "CSRF_REQUIRED",
                    "Missing required CSRF header for cookie-based cart mutation.",
                    HttpStatus.FORBIDDEN
            );
        }
        if (cartRateLimiter != null) {
            cartRateLimiter.checkAndConsume(request.getRemoteAddr());
        }
    }

    @PostMapping("/merge")
    public ApiResponse<CartDto> mergeGuestCart(
            @AuthenticationPrincipal ZyntroPrincipal principal,
            @RequestParam(defaultValue = "en") String locale,
            HttpServletRequest request,
            HttpServletResponse response
    ) {
        String guestToken = cartCookieHelper.resolveGuestToken(request);
        CartDto merged = cartService.mergeGuestCartIntoUser(guestToken, principal.userId(), locale);
        cartCookieHelper.clearGuestCookie(response);
        return ApiResponse.ok(merged);
    }
}
