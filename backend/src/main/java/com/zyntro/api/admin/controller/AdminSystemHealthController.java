package com.zyntro.api.admin.controller;

import com.zyntro.api.admin.dto.AdminSystemHealthDto;
import com.zyntro.api.admin.service.AdminSystemHealthService;
import com.zyntro.api.common.api.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/system")
@PreAuthorize("hasRole('SUPER_ADMIN')")
@RequiredArgsConstructor
public class AdminSystemHealthController {

    private final AdminSystemHealthService adminSystemHealthService;

    @GetMapping("/health")
    public ApiResponse<AdminSystemHealthDto> getSystemHealth() {
        return ApiResponse.ok(adminSystemHealthService.getSystemHealth());
    }
}
