package com.zyntro.api.search.controller;

import com.zyntro.api.common.api.ApiResponse;
import com.zyntro.api.search.dto.AdminReindexResultDto;
import com.zyntro.api.search.dto.AdminSearchStatusDto;
import com.zyntro.api.search.service.SearchSyncService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/search")
@PreAuthorize("hasAnyRole('CATALOG_MANAGER', 'SUPER_ADMIN')")
@RequiredArgsConstructor
public class AdminSearchController {

    private final SearchSyncService searchSyncService;

    @GetMapping("/status")
    public ApiResponse<AdminSearchStatusDto> getStatus() {
        return ApiResponse.ok(searchSyncService.getStatus());
    }

    @PostMapping("/reindex")
    public ApiResponse<AdminReindexResultDto> triggerReindex() {
        return ApiResponse.ok(searchSyncService.fullReindex(), "Search catalog reindexed successfully.");
    }
}
