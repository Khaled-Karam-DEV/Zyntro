package com.zyntro.api.media.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record PresignUploadRequest(
        @NotBlank(message = "Filename is required.")
        @Size(max = 200, message = "Filename must not exceed 200 characters.")
        String filename,

        @NotBlank(message = "Content type is required.")
        @Size(max = 100, message = "Content type must not exceed 100 characters.")
        String contentType,

        @NotNull(message = "File size is required.")
        @Min(value = 1, message = "File size must be at least 1 byte.")
        Long fileSizeBytes
) {
}
