package com.zyntro.api.media.controller;

import com.zyntro.api.common.api.ApiResponse;
import com.zyntro.api.media.dto.PresignUploadRequest;
import com.zyntro.api.media.dto.PresignUploadResponse;
import com.zyntro.api.media.service.MediaStorageService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/media")
@PreAuthorize("hasAnyRole('CATALOG_MANAGER', 'SUPER_ADMIN')")
@RequiredArgsConstructor
public class AdminMediaController {

    private final MediaStorageService mediaStorageService;

    @PostMapping("/presign")
    public ApiResponse<PresignUploadResponse> presignProductImageUpload(
            @Valid @RequestBody PresignUploadRequest request
    ) {
        return ApiResponse.ok(
                mediaStorageService.createPresignedUpload(request),
                "Presigned upload URL generated."
        );
    }
}
