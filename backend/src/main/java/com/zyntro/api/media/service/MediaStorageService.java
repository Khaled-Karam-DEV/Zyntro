package com.zyntro.api.media.service;

import com.zyntro.api.media.dto.MediaUploadResponse;
import com.zyntro.api.media.dto.PresignUploadRequest;
import com.zyntro.api.media.dto.PresignUploadResponse;
import com.zyntro.api.media.dto.StoredMediaObject;

import java.util.List;
import java.util.function.Consumer;

public interface MediaStorageService {

    boolean ensureBucketReady();

    PresignUploadResponse createPresignedUpload(PresignUploadRequest request);

    MediaUploadResponse uploadSanitizedImage(byte[] rawBytes);

    void verifyUploadedObject(String objectKey);

    void putSeedObject(String objectKey, byte[] bytes, String contentType);

    String buildPublicUrl(String objectKey);

    String normalizeAndValidateKey(String rawKey);

    void deleteObjectQuietly(String objectKey);

    List<StoredMediaObject> listObjects(String prefix);

    default void forEachObjectPage(String prefix, Consumer<List<StoredMediaObject>> pageConsumer) {
        List<StoredMediaObject> all = listObjects(prefix);
        if (!all.isEmpty()) {
            pageConsumer.accept(all);
        }
    }
}
