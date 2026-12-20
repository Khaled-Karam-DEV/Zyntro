package com.zyntro.api.search.controller;

import com.zyntro.api.admin.service.AdminAuditService;
import com.zyntro.api.auth.security.ZyntroPrincipal;
import com.zyntro.api.common.api.ApiResponse;
import com.zyntro.api.search.dto.AdminReindexResultDto;
import com.zyntro.api.search.dto.AdminSearchStatusDto;
import com.zyntro.api.search.service.SearchSyncService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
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
    private final AdminAuditService adminAuditService;

    @GetMapping("/status")
    public ApiResponse<AdminSearchStatusDto> getStatus() {
        return ApiResponse.ok(searchSyncService.getStatus());
    }

    @PostMapping("/reindex")
    public ApiResponse<AdminReindexResultDto> triggerReindex(@AuthenticationPrincipal ZyntroPrincipal principal) {
        AdminReindexResultDto result = searchSyncService.fullReindex();
        adminAuditService.record(principal, "SEARCH_REINDEX", "SEARCH_INDEX", result.collectionName(), null, result);
        return ApiResponse.ok(result, "Search catalog reindexed successfully.");
    }
}
