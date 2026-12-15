package com.zyntro.api.media.service;

import com.zyntro.api.common.exception.AppException;
import com.zyntro.api.media.config.MediaProperties;
import com.zyntro.api.media.dto.PresignUploadRequest;
import com.zyntro.api.media.dto.PresignUploadResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import software.amazon.awssdk.core.ResponseBytes;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.CreateBucketRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.HeadBucketRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectResponse;
import software.amazon.awssdk.services.s3.model.NoSuchBucketException;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutBucketCorsRequest;
import software.amazon.awssdk.services.s3.model.PutBucketPolicyRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.PresignedPutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest;

import java.net.URI;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class S3MediaStorageServiceTest {

    @Mock
    private S3Client s3Client;
    @Mock
    private S3Presigner s3Presigner;

    private S3MediaStorageService service;

    @BeforeEach
    void setUp() {
        MediaProperties props = new MediaProperties(
                "http://localhost:9000",
                "http://localhost:9000",
                "us-east-1",
                "zyntro-media",
                "zyntro_minio",
                "secret",
                300,
                5_242_880L,
                24,
                List.of("image/jpeg", "image/png", "image/webp", "image/avif"),
                List.of("http://localhost:3000"),
                true,
                true,
                3_600_000L
        );
        service = new S3MediaStorageService(s3Client, s3Presigner, props);
    }

    @Test
    void ensureBucketReadyCreatesMissingBucketAndAppliesPolicyAndCors() {
        when(s3Client.headBucket(any(HeadBucketRequest.class)))
                .thenThrow(NoSuchBucketException.builder().message("missing").build());

        boolean ready = service.ensureBucketReady();
        assertTrue(ready);
        verify(s3Client).createBucket(any(CreateBucketRequest.class));
        verify(s3Client).putBucketPolicy(any(PutBucketPolicyRequest.class));
        verify(s3Client).putBucketCors(any(PutBucketCorsRequest.class));
    }

    @Test
    void createPresignedUploadEnforcesMimeAllowlistSizeLimitAndSafeUuidKey() throws Exception {
        PresignedPutObjectRequest presigned = mock(PresignedPutObjectRequest.class);
        when(presigned.url()).thenReturn(URI.create("http://localhost:9000/zyntro-media/products/uploads/2026/12/x.webp?sig=1").toURL());
        when(s3Presigner.presignPutObject(any(PutObjectPresignRequest.class))).thenReturn(presigned);

        PresignUploadResponse res = service.createPresignedUpload(
                new PresignUploadRequest("malicious../../file.exe", "IMAGE/WEBP", 102_400L)
        );
        assertTrue(res.objectKey().startsWith("products/uploads/"));
        assertTrue(res.objectKey().endsWith(".webp"));
        assertEquals("http://localhost:9000/zyntro-media/" + res.objectKey(), res.publicUrl());
        assertEquals("image/webp", res.requiredHeaders().get("Content-Type"));

        assertEquals("INVALID_MEDIA_TYPE", assertThrows(
                AppException.class,
                () -> service.createPresignedUpload(new PresignUploadRequest("doc.pdf", "application/pdf", 1024L))
        ).getErrorCode());

        assertEquals("MEDIA_TOO_LARGE", assertThrows(
                AppException.class,
                () -> service.createPresignedUpload(new PresignUploadRequest("huge.png", "image/png", 10_000_000L))
        ).getErrorCode());
    }

    @Test
    void verifyUploadedObjectRejectsTraversalAndMissingObjectsAndAcceptsValidImage() {
        assertEquals("INVALID_MEDIA_KEY", assertThrows(
                AppException.class,
                () -> service.verifyUploadedObject("products/../secret.png")
        ).getErrorCode());

        when(s3Client.headObject(any(HeadObjectRequest.class)))
                .thenThrow(NoSuchKeyException.builder().message("missing").build());
        assertEquals("MEDIA_NOT_FOUND", assertThrows(
                AppException.class,
                () -> service.verifyUploadedObject("products/uploads/2026/12/missing.png")
        ).getErrorCode());

        when(s3Client.headObject(any(HeadObjectRequest.class)))
                .thenReturn(HeadObjectResponse.builder().contentLength(2048L).contentType("image/png").build());
        when(s3Client.getObjectAsBytes(any(GetObjectRequest.class)))
                .thenReturn(ResponseBytes.fromByteArray(
                        GetObjectResponse.builder().build(),
                        new byte[]{(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 13}
                ));
        assertDoesNotThrow(() -> service.verifyUploadedObject("products/uploads/2026/12/valid.png"));

        when(s3Client.getObjectAsBytes(any(GetObjectRequest.class)))
                .thenReturn(ResponseBytes.fromByteArray(
                        GetObjectResponse.builder().build(),
                        "<html><script>alert(1)</script>".getBytes()
                ));
        assertEquals("INVALID_MEDIA_TYPE", assertThrows(
                AppException.class,
                () -> service.verifyUploadedObject("products/uploads/2026/12/spoofed.png")
        ).getErrorCode());
    }
}
