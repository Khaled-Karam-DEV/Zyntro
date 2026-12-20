package com.zyntro.api.media.controller;

import com.zyntro.api.common.api.ApiResponse;
import com.zyntro.api.common.exception.AppException;
import com.zyntro.api.media.config.MediaProperties;
import com.zyntro.api.media.dto.MediaUploadResponse;
import com.zyntro.api.media.dto.PresignUploadRequest;
import com.zyntro.api.media.dto.PresignUploadResponse;
import com.zyntro.api.media.service.MediaStorageService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

@RestController
@RequestMapping("/api/v1/admin/media")
@PreAuthorize("hasAnyRole('CATALOG_MANAGER', 'SUPER_ADMIN')")
@RequiredArgsConstructor
public class AdminMediaController {

    private static final long DEFAULT_MAX_FILE_BYTES = 5_242_880L;

    private final MediaStorageService mediaStorageService;
    private final ObjectProvider<MediaProperties> mediaPropertiesProvider;

    @PostMapping("/presign")
    public ApiResponse<PresignUploadResponse> presignProductImageUpload(
            @Valid @RequestBody PresignUploadRequest request
    ) {
        return ApiResponse.ok(
                mediaStorageService.createPresignedUpload(request),
                "Presigned upload URL generated."
        );
    }

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<MediaUploadResponse> uploadSanitizedProductImage(
            @RequestParam("file") MultipartFile file
    ) {
        MediaProperties props = mediaPropertiesProvider.getIfAvailable();
        long maxBytes = props != null ? props.maxFileSizeBytes() : DEFAULT_MAX_FILE_BYTES;
        if (file == null || file.isEmpty()) {
            throw new AppException("MEDIA_TOO_LARGE", "Uploaded image file must not be empty.", HttpStatus.BAD_REQUEST);
        }
        if (file.getSize() > maxBytes) {
            throw new AppException(
                    "MEDIA_TOO_LARGE",
                    "Image file size must not exceed " + maxBytes + " bytes.",
                    HttpStatus.BAD_REQUEST
            );
        }
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException ex) {
            throw new AppException("MEDIA_CORRUPTED", "Could not read uploaded image bytes.", HttpStatus.BAD_REQUEST);
        }
        return ApiResponse.ok(
                mediaStorageService.uploadSanitizedImage(bytes),
                "Media uploaded and sanitized."
        );
    }
}
