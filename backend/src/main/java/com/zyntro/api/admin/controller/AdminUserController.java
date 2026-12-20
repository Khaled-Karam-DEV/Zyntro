package com.zyntro.api.admin.controller;

import com.zyntro.api.admin.dto.AdminDtos.AdminUpdateUserRoleRequest;
import com.zyntro.api.admin.dto.AdminDtos.AdminUserDto;
import com.zyntro.api.admin.service.AdminUserService;
import com.zyntro.api.auth.domain.Role;
import com.zyntro.api.auth.security.ZyntroPrincipal;
import com.zyntro.api.common.api.ApiResponse;
import com.zyntro.api.common.api.PagedResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/users")
@PreAuthorize("hasRole('SUPER_ADMIN')")
@RequiredArgsConstructor
public class AdminUserController {

    private final AdminUserService adminUserService;

    @GetMapping
    public ApiResponse<PagedResponse<AdminUserDto>> listUsers(
            @RequestParam(required = false) Role role,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ApiResponse.ok(adminUserService.listUsers(role, q, page, size));
    }

    @PatchMapping("/{id}/role")
    public ApiResponse<AdminUserDto> updateUserRole(
            @AuthenticationPrincipal ZyntroPrincipal principal,
            @PathVariable UUID id,
            @Valid @RequestBody AdminUpdateUserRoleRequest request
    ) {
        return ApiResponse.ok(adminUserService.updateUserRole(id, request, principal), "User role updated.");
    }
}
