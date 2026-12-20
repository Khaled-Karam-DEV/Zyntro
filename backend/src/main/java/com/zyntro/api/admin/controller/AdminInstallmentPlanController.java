package com.zyntro.api.admin.controller;

import com.zyntro.api.admin.dto.AdminDtos.AdminInstallmentActiveRequest;
import com.zyntro.api.admin.dto.AdminDtos.AdminInstallmentPlanDto;
import com.zyntro.api.admin.dto.AdminDtos.AdminInstallmentPlanRequest;
import com.zyntro.api.admin.service.AdminInstallmentPlanService;
import com.zyntro.api.auth.security.ZyntroPrincipal;
import com.zyntro.api.common.api.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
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
@RequestMapping("/api/v1/admin/installment-plans")
@PreAuthorize("hasRole('SUPER_ADMIN')")
@RequiredArgsConstructor
public class AdminInstallmentPlanController {

    private final AdminInstallmentPlanService installmentPlanService;

    @GetMapping
    public ApiResponse<List<AdminInstallmentPlanDto>> listAll() {
        return ApiResponse.ok(installmentPlanService.listAll());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<AdminInstallmentPlanDto> create(
            @AuthenticationPrincipal ZyntroPrincipal principal,
            @Valid @RequestBody AdminInstallmentPlanRequest request
    ) {
        return ApiResponse.ok(installmentPlanService.create(request, principal), "Installment plan created.");
    }

    @PutMapping("/{id}")
    public ApiResponse<AdminInstallmentPlanDto> update(
            @AuthenticationPrincipal ZyntroPrincipal principal,
            @PathVariable UUID id,
            @Valid @RequestBody AdminInstallmentPlanRequest request
    ) {
        return ApiResponse.ok(installmentPlanService.update(id, request, principal), "Installment plan updated.");
    }

    @PatchMapping("/{id}/active")
    public ApiResponse<AdminInstallmentPlanDto> setActive(
            @AuthenticationPrincipal ZyntroPrincipal principal,
            @PathVariable UUID id,
            @Valid @RequestBody AdminInstallmentActiveRequest request
    ) {
        return ApiResponse.ok(installmentPlanService.setActive(id, request.active(), principal), "Installment plan status updated.");
    }
}
