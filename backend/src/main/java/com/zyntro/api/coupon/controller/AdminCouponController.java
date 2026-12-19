package com.zyntro.api.coupon.controller;

import com.zyntro.api.common.api.ApiResponse;
import com.zyntro.api.coupon.dto.CouponDtos.AdminCouponDto;
import com.zyntro.api.coupon.dto.CouponDtos.CouponActiveRequest;
import com.zyntro.api.coupon.dto.CouponDtos.CouponRequest;
import com.zyntro.api.coupon.service.CouponService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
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
@RequestMapping("/api/v1/admin/coupons")
@PreAuthorize("hasAnyRole('SUPER_ADMIN','CATALOG_MANAGER')")
@RequiredArgsConstructor
public class AdminCouponController {

    private final CouponService couponService;

    @GetMapping
    public ApiResponse<List<AdminCouponDto>> list() {
        return ApiResponse.ok(couponService.listAllAdmin());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<AdminCouponDto> create(@Valid @RequestBody CouponRequest request) {
        return ApiResponse.ok(couponService.createAdmin(request));
    }

    @PutMapping("/{id}")
    public ApiResponse<AdminCouponDto> update(@PathVariable UUID id, @Valid @RequestBody CouponRequest request) {
        return ApiResponse.ok(couponService.updateAdmin(id, request));
    }

    @PatchMapping("/{id}/active")
    public ApiResponse<AdminCouponDto> setActive(@PathVariable UUID id, @RequestBody CouponActiveRequest request) {
        return ApiResponse.ok(couponService.setActiveAdmin(id, request.active()));
    }
}
