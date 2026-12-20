package com.zyntro.api.media.service;

import com.zyntro.api.common.exception.AppException;
import com.zyntro.api.media.config.MediaProperties;
import com.zyntro.api.media.dto.MediaUploadResponse;
import com.zyntro.api.media.dto.PresignUploadRequest;
import com.zyntro.api.media.dto.PresignUploadResponse;
import com.zyntro.api.media.dto.StoredMediaObject;
import com.zyntro.api.observability.ZyntroMetrics;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.BucketAlreadyExistsException;
import software.amazon.awssdk.services.s3.model.BucketAlreadyOwnedByYouException;
import software.amazon.awssdk.services.s3.model.CORSRule;
import software.amazon.awssdk.services.s3.model.CreateBucketRequest;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadBucketRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectResponse;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Request;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Response;
import software.amazon.awssdk.services.s3.model.NoSuchBucketException;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutBucketCorsRequest;
import software.amazon.awssdk.services.s3.model.PutBucketPolicyRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;
import software.amazon.awssdk.services.s3.model.S3Object;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.PresignedPutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Slf4j
@Service
public class S3MediaStorageService implements MediaStorageService {

    private static final Pattern SAFE_PRODUCT_KEY =
            Pattern.compile("^products/[a-z0-9][a-z0-9/_-]*\\.(jpg|jpeg|png|webp|avif)$");
    private static final DateTimeFormatter YEAR_MONTH =
            DateTimeFormatter.ofPattern("yyyy/MM").withZone(ZoneOffset.UTC);
    private static final Map<String, String> EXTENSION_BY_MIME = Map.of(
            "image/jpeg", "jpg",
            "image/png", "png",
            "image/webp", "webp",
            "image/avif", "avif"
    );

    private final S3Client s3Client;
    private final S3Presigner s3Presigner;
    private final MediaProperties props;
    private final ImageSanitizationService imageSanitizationService;
    private final ObjectProvider<ZyntroMetrics> metricsProvider;
    private final Clock clock = Clock.systemUTC();

    @Autowired
    public S3MediaStorageService(
            S3Client s3Client,
            S3Presigner s3Presigner,
            MediaProperties props,
            ImageSanitizationService imageSanitizationService,
            ObjectProvider<ZyntroMetrics> metricsProvider
    ) {
        this.s3Client = s3Client;
        this.s3Presigner = s3Presigner;
        this.props = props;
        this.imageSanitizationService = imageSanitizationService;
        this.metricsProvider = metricsProvider;
    }

    public S3MediaStorageService(S3Client s3Client, S3Presigner s3Presigner, MediaProperties props) {
        this(s3Client, s3Presigner, props, new ImageSanitizationService(), null);
    }

    @Override
    public boolean ensureBucketReady() {
        if (!props.bootstrapEnabled()) {
            return false;
        }
        try {
            if (!bucketExists()) {
                try {
                    s3Client.createBucket(CreateBucketRequest.builder().bucket(props.bucket()).build());
                    log.info("Created MinIO/S3 bucket '{}'.", props.bucket());
                } catch (BucketAlreadyOwnedByYouException | BucketAlreadyExistsException ignored) {
                    // Concurrent startup created the bucket first.
                }
            }
            applyReadPolicy();
            applyBucketCors();
            return true;
        } catch (RuntimeException ex) {
            log.warn("MinIO/S3 bucket bootstrap skipped or unreachable: {}", ex.getMessage());
            return false;
        }
    }

    @Override
    public PresignUploadResponse createPresignedUpload(PresignUploadRequest request) {
        String contentType = normalizeContentType(request.contentType());
        Set<String> allowed = allowedContentTypeSet();
        if (!allowed.contains(contentType)) {
            throw new AppException(
                    "INVALID_MEDIA_TYPE",
                    "Unsupported media content type '" + contentType + "'. Allowed: " + String.join(", ", allowed),
                    HttpStatus.BAD_REQUEST
            );
        }

        long size = request.fileSizeBytes() == null ? 0L : request.fileSizeBytes();
        if (size <= 0 || size > props.maxFileSizeBytes()) {
            throw new AppException(
                    "MEDIA_TOO_LARGE",
                    "Image file size must be between 1 byte and " + props.maxFileSizeBytes() + " bytes.",
                    HttpStatus.BAD_REQUEST
            );
        }

        String ext = EXTENSION_BY_MIME.getOrDefault(contentType, "png");
        Instant now = clock.instant();
        String objectKey = "products/uploads/" + YEAR_MONTH.format(now) + "/" + UUID.randomUUID() + "." + ext;

        PutObjectRequest putRequest = PutObjectRequest.builder()
                .bucket(props.bucket())
                .key(objectKey)
                .contentType(contentType)
                .contentLength(size)
                .build();

        Duration ttl = Duration.ofSeconds(props.presignTtlSeconds());
        PresignedPutObjectRequest presigned = s3Presigner.presignPutObject(
                PutObjectPresignRequest.builder()
                        .signatureDuration(ttl)
                        .putObjectRequest(putRequest)
                        .build()
        );

        return new PresignUploadResponse(
                objectKey,
                presigned.url().toString(),
                buildPublicUrl(objectKey),
                contentType,
                size,
                now.plus(ttl),
                Map.of("Content-Type", contentType)
        );
    }

    @Override
    public MediaUploadResponse uploadSanitizedImage(byte[] rawBytes) {
        ZyntroMetrics metrics = metricsProvider != null ? metricsProvider.getIfAvailable() : null;
        try {
            ImageSanitizationService.SanitizedImage sanitized =
                    imageSanitizationService.sanitize(rawBytes, props.maxFileSizeBytes(), allowedContentTypeSet());
            String ext = EXTENSION_BY_MIME.getOrDefault(sanitized.contentType(), "png");
            Instant now = clock.instant();
            String objectKey = "products/uploads/" + YEAR_MONTH.format(now) + "/" + UUID.randomUUID() + "." + ext;

            s3Client.putObject(
                    PutObjectRequest.builder()
                            .bucket(props.bucket())
                            .key(objectKey)
                            .contentType(sanitized.contentType())
                            .contentLength((long) sanitized.bytes().length)
                            .cacheControl("public, max-age=31536000, immutable")
                            .build(),
                    RequestBody.fromBytes(sanitized.bytes())
            );
            if (metrics != null) {
                metrics.recordMediaUpload("proxy", "success");
            }
            return new MediaUploadResponse(
                    objectKey,
                    buildPublicUrl(objectKey),
                    sanitized.contentType(),
                    sanitized.bytes().length,
                    sanitized.width(),
                    sanitized.height(),
                    sanitized.exifStripped()
            );
        } catch (AppException ex) {
            if (metrics != null) {
                metrics.recordMediaUpload("proxy", "rejected");
            }
            throw ex;
        } catch (RuntimeException ex) {
            if (metrics != null) {
                metrics.recordMediaUpload("proxy", "error");
            }
            throw new AppException(
                    "MEDIA_STORAGE_UNAVAILABLE",
                    "Could not upload media object to storage.",
                    HttpStatus.SERVICE_UNAVAILABLE
            );
        }
    }

    @Override
    public void verifyUploadedObject(String rawObjectKey) {
        String objectKey = normalizeAndValidateKey(rawObjectKey);
        HeadObjectResponse head;
        try {
            head = s3Client.headObject(HeadObjectRequest.builder()
                    .bucket(props.bucket())
                    .key(objectKey)
                    .build());
        } catch (NoSuchKeyException ex) {
            throw new AppException(
                    "MEDIA_NOT_FOUND",
                    "Media object '" + objectKey + "' was not found in storage.",
                    HttpStatus.BAD_REQUEST
            );
        } catch (S3Exception ex) {
            if (ex.statusCode() == 404) {
                throw new AppException(
                        "MEDIA_NOT_FOUND",
                        "Media object '" + objectKey + "' was not found in storage.",
                        HttpStatus.BAD_REQUEST
                );
            }
            throw new AppException(
                    "MEDIA_STORAGE_UNAVAILABLE",
                    "Could not verify media object in storage.",
                    HttpStatus.SERVICE_UNAVAILABLE
            );
        } catch (RuntimeException ex) {
            throw new AppException(
                    "MEDIA_STORAGE_UNAVAILABLE",
                    "Media storage service is unreachable.",
                    HttpStatus.SERVICE_UNAVAILABLE
            );
        }

        long length = head.contentLength() == null ? 0L : head.contentLength();
        if (length <= 0 || length > props.maxFileSizeBytes()) {
            deleteObjectQuietly(objectKey);
            throw new AppException(
                    "MEDIA_TOO_LARGE",
                    "Uploaded media '" + objectKey + "' exceeds maximum allowed size.",
                    HttpStatus.BAD_REQUEST
            );
        }
        String storedType = normalizeContentType(head.contentType());
        if (!allowedContentTypeSet().contains(storedType)) {
            deleteObjectQuietly(objectKey);
            throw new AppException(
                    "INVALID_MEDIA_TYPE",
                    "Uploaded media '" + objectKey + "' has unsupported content type '" + storedType + "'.",
                    HttpStatus.BAD_REQUEST
            );
        }

        byte[] headerBytes;
        try {
            headerBytes = s3Client.getObjectAsBytes(GetObjectRequest.builder()
                    .bucket(props.bucket())
                    .key(objectKey)
                    .range("bytes=0-31")
                    .build()).asByteArray();
        } catch (NoSuchKeyException ex) {
            throw new AppException(
                    "MEDIA_NOT_FOUND",
                    "Media object '" + objectKey + "' was not found in storage.",
                    HttpStatus.BAD_REQUEST
            );
        } catch (S3Exception ex) {
            if (ex.statusCode() == 404) {
                throw new AppException(
                        "MEDIA_NOT_FOUND",
                        "Media object '" + objectKey + "' was not found in storage.",
                        HttpStatus.BAD_REQUEST
                );
            }
            throw new AppException(
                    "MEDIA_STORAGE_UNAVAILABLE",
                    "Could not verify media object contents in storage.",
                    HttpStatus.SERVICE_UNAVAILABLE
            );
        } catch (RuntimeException ex) {
            throw new AppException(
                    "MEDIA_STORAGE_UNAVAILABLE",
                    "Media storage service is unreachable.",
                    HttpStatus.SERVICE_UNAVAILABLE
            );
        }

        if (!imageSanitizationService.matchesDeclaredMagicBytes(storedType, headerBytes)) {
            deleteObjectQuietly(objectKey);
            throw new AppException(
                    "INVALID_MEDIA_TYPE",
                    "Uploaded media '" + objectKey + "' binary signature does not match '" + storedType + "'.",
                    HttpStatus.BAD_REQUEST
            );
        }
    }

    @Override
    public void putSeedObject(String rawObjectKey, byte[] bytes, String contentType) {
        String objectKey = normalizeAndValidateKey(rawObjectKey);
        s3Client.putObject(
                PutObjectRequest.builder()
                        .bucket(props.bucket())
                        .key(objectKey)
                        .contentType(normalizeContentType(contentType))
                        .cacheControl("public, max-age=86400")
                        .build(),
                RequestBody.fromBytes(bytes)
        );
    }

    @Override
    public String buildPublicUrl(String rawObjectKey) {
        String objectKey = normalizeAndValidateKey(rawObjectKey);
        String base = props.publicBaseUrl().replaceAll("/+$", "");
        if (Boolean.FALSE.equals(props.includeBucketInPublicUrl())) {
            return base + "/" + objectKey;
        }
        return base + "/" + props.bucket() + "/" + objectKey;
    }

    @Override
    public String normalizeAndValidateKey(String rawKey) {
        if (rawKey == null || rawKey.isBlank()) {
            throw new AppException("INVALID_MEDIA_KEY", "Media object key is required.", HttpStatus.BAD_REQUEST);
        }
        String normalized = rawKey.trim().toLowerCase(Locale.ROOT);
        if (normalized.contains("..") || normalized.contains("//") || !SAFE_PRODUCT_KEY.matcher(normalized).matches()) {
            throw new AppException(
                    "INVALID_MEDIA_KEY",
                    "Media key '" + normalized + "' must reside under products/ and end with jpg, jpeg, png, webp, or avif.",
                    HttpStatus.BAD_REQUEST
            );
        }
        return normalized;
    }

    @Override
    public void deleteObjectQuietly(String rawObjectKey) {
        if (rawObjectKey == null || rawObjectKey.isBlank()) {
            return;
        }
        try {
            String objectKey = normalizeAndValidateKey(rawObjectKey);
            s3Client.deleteObject(DeleteObjectRequest.builder()
                    .bucket(props.bucket())
                    .key(objectKey)
                    .build());
        } catch (RuntimeException ex) {
            log.warn("Failed to delete media object '{}': {}", rawObjectKey, ex.getMessage());
        }
    }

    @Override
    public List<StoredMediaObject> listObjects(String prefix) {
        List<StoredMediaObject> objects = new ArrayList<>();
        forEachObjectPage(prefix, objects::addAll);
        return objects;
    }

    @Override
    public void forEachObjectPage(String prefix, Consumer<List<StoredMediaObject>> pageConsumer) {
        String continuationToken = null;
        do {
            ListObjectsV2Response response = s3Client.listObjectsV2(ListObjectsV2Request.builder()
                    .bucket(props.bucket())
                    .prefix(prefix)
                    .continuationToken(continuationToken)
                    .build());
            if (response.contents() != null && !response.contents().isEmpty()) {
                List<StoredMediaObject> page = new ArrayList<>(response.contents().size());
                for (S3Object item : response.contents()) {
                    page.add(new StoredMediaObject(
                            item.key(),
                            item.lastModified(),
                            item.size() == null ? 0L : item.size()
                    ));
                }
                pageConsumer.accept(page);
            }
            continuationToken = Boolean.TRUE.equals(response.isTruncated())
                    ? response.nextContinuationToken()
                    : null;
        } while (continuationToken != null);
    }

    private boolean bucketExists() {
        try {
            s3Client.headBucket(HeadBucketRequest.builder().bucket(props.bucket()).build());
            return true;
        } catch (NoSuchBucketException ex) {
            return false;
        } catch (S3Exception ex) {
            if (ex.statusCode() == 404) {
                return false;
            }
            throw ex;
        }
    }

    private void applyReadPolicy() {
        String policy = """
                {
                  "Version": "2012-10-17",
                  "Statement": [
                    {
                      "Effect": "Allow",
                      "Principal": "*",
                      "Action": ["s3:GetObject"],
                      "Resource": ["arn:aws:s3:::%s/products/*"]
                    }
                  ]
                }
                """.formatted(props.bucket());
        try {
            s3Client.putBucketPolicy(PutBucketPolicyRequest.builder()
                    .bucket(props.bucket())
                    .policy(policy)
                    .build());
        } catch (RuntimeException ex) {
            log.warn("Could not apply public read policy on bucket '{}': {}", props.bucket(), ex.getMessage());
        }
    }

    private void applyBucketCors() {
        try {
            CORSRule rule = CORSRule.builder()
                    .allowedOrigins(props.corsAllowedOrigins())
                    .allowedMethods("GET", "PUT", "HEAD")
                    .allowedHeaders("*")
                    .exposeHeaders("ETag")
                    .maxAgeSeconds(3600)
                    .build();
            s3Client.putBucketCors(PutBucketCorsRequest.builder()
                    .bucket(props.bucket())
                    .corsConfiguration(c -> c.corsRules(rule))
                    .build());
        } catch (RuntimeException ex) {
            log.warn("Could not apply CORS rules on bucket '{}': {}", props.bucket(), ex.getMessage());
        }
    }

    private Set<String> allowedContentTypeSet() {
        return props.allowedContentTypes().stream()
                .map(this::normalizeContentType)
                .collect(Collectors.toSet());
    }

    private String normalizeContentType(String raw) {
        if (raw == null) {
            return "";
        }
        String trimmed = raw.trim().toLowerCase(Locale.ROOT);
        int semicolon = trimmed.indexOf(';');
        return semicolon >= 0 ? trimmed.substring(0, semicolon).trim() : trimmed;
    }
}
