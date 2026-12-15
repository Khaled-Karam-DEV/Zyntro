package com.zyntro.api.media.service;

import com.zyntro.api.media.dto.PresignUploadRequest;
import com.zyntro.api.media.dto.PresignUploadResponse;
import com.zyntro.api.media.dto.StoredMediaObject;

import java.util.List;

public interface MediaStorageService {

    boolean ensureBucketReady();

    PresignUploadResponse createPresignedUpload(PresignUploadRequest request);

    void verifyUploadedObject(String objectKey);

    boolean uploadSeedObjectIfAbsent(String objectKey, byte[] bytes, String contentType);

    void putSeedObject(String objectKey, byte[] bytes, String contentType);

    String buildPublicUrl(String objectKey);

    String normalizeAndValidateKey(String rawKey);

    void deleteObjectQuietly(String objectKey);

    List<StoredMediaObject> listObjects(String prefix);
}
