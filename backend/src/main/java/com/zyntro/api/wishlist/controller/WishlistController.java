package com.zyntro.api.wishlist.controller;

import com.zyntro.api.auth.security.ZyntroPrincipal;
import com.zyntro.api.cart.dto.CartDtos.CartDto;
import com.zyntro.api.common.api.ApiResponse;
import com.zyntro.api.wishlist.dto.WishlistDtos.WishlistAddRequest;
import com.zyntro.api.wishlist.dto.WishlistDtos.WishlistItemDto;
import com.zyntro.api.wishlist.service.WishlistService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/wishlist")
@RequiredArgsConstructor
public class WishlistController {

    private final WishlistService wishlistService;

    @GetMapping
    public ApiResponse<List<WishlistItemDto>> list(
            @AuthenticationPrincipal ZyntroPrincipal principal,
            @RequestParam(defaultValue = "en") String locale
    ) {
        return ApiResponse.ok(wishlistService.listWishlist(principal.userId(), locale));
    }

    @PostMapping("/{productId}")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<WishlistItemDto> add(
            @AuthenticationPrincipal ZyntroPrincipal principal,
            @PathVariable UUID productId,
            @Valid @RequestBody(required = false) WishlistAddRequest body,
            @RequestParam(defaultValue = "en") String locale
    ) {
        String sku = body != null ? body.sku() : null;
        return ApiResponse.ok(wishlistService.addToWishlist(principal.userId(), productId, sku, locale));
    }

    @DeleteMapping("/{productId}")
    public ApiResponse<Void> remove(
            @AuthenticationPrincipal ZyntroPrincipal principal,
            @PathVariable UUID productId
    ) {
        wishlistService.removeFromWishlist(principal.userId(), productId);
        return ApiResponse.ok(null, "Removed from wishlist.");
    }

    @PostMapping("/{productId}/move-to-cart")
    public ApiResponse<CartDto> moveToCart(
            @AuthenticationPrincipal ZyntroPrincipal principal,
            @PathVariable UUID productId,
            @RequestParam(defaultValue = "en") String locale
    ) {
        return ApiResponse.ok(wishlistService.moveToCart(principal.userId(), productId, locale));
    }
}
