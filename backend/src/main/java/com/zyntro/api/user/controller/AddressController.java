package com.zyntro.api.user.controller;

import com.zyntro.api.auth.security.ZyntroPrincipal;
import com.zyntro.api.common.api.ApiResponse;
import com.zyntro.api.user.dto.AddressDto;
import com.zyntro.api.user.dto.AddressRequest;
import com.zyntro.api.user.service.AddressService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/users/me/addresses")
@RequiredArgsConstructor
public class AddressController {

    private final AddressService addressService;

    @GetMapping
    public ApiResponse<List<AddressDto>> list(@AuthenticationPrincipal ZyntroPrincipal principal) {
        return ApiResponse.ok(addressService.list(principal.userId()));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<AddressDto> create(
            @AuthenticationPrincipal ZyntroPrincipal principal,
            @Valid @RequestBody AddressRequest request
    ) {
        return ApiResponse.ok(addressService.create(principal.userId(), request));
    }

    @PutMapping("/{id}")
    public ApiResponse<AddressDto> update(
            @AuthenticationPrincipal ZyntroPrincipal principal,
            @PathVariable UUID id,
            @Valid @RequestBody AddressRequest request
    ) {
        return ApiResponse.ok(addressService.update(principal.userId(), id, request));
    }

    @PatchMapping("/{id}/default")
    public ApiResponse<AddressDto> setDefault(
            @AuthenticationPrincipal ZyntroPrincipal principal,
            @PathVariable UUID id
    ) {
        return ApiResponse.ok(addressService.setDefault(principal.userId(), id));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(
            @AuthenticationPrincipal ZyntroPrincipal principal,
            @PathVariable UUID id
    ) {
        addressService.delete(principal.userId(), id);
        return ApiResponse.ok(null, "Address deleted.");
    }
}
