package com.zyntro.api.admin.controller;

import com.zyntro.api.admin.dto.AdminDtos.AdminAnalyticsOverviewDto;
import com.zyntro.api.admin.service.AdminAnalyticsService;
import com.zyntro.api.common.api.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/analytics")
@PreAuthorize("hasRole('SUPER_ADMIN')")
@RequiredArgsConstructor
public class AdminAnalyticsController {

    private final AdminAnalyticsService analyticsService;

    @GetMapping("/overview")
    public ApiResponse<AdminAnalyticsOverviewDto> getOverview(@RequestParam(defaultValue = "30") int days) {
        return ApiResponse.ok(analyticsService.getOverview(days));
    }
}
