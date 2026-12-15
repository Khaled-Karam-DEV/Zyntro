package com.zyntro.api.media.config;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertThrows;

class MediaStorageConfigTest {

    @Test
    void rejectsBlankS3CredentialsInsteadOfAnonymousFallback() {
        MediaStorageConfig config = new MediaStorageConfig();
        MediaProperties blankSecret = new MediaProperties(
                "http://localhost:9000",
                "http://localhost:9000",
                "us-east-1",
                "zyntro-media",
                "zyntro_minio",
                "   ",
                300,
                5_242_880L,
                24,
                List.of("image/png"),
                List.of("http://localhost:3000"),
                true,
                true,
                3_600_000L
        );

        assertThrows(IllegalStateException.class, () -> config.s3Client(blankSecret));
        assertThrows(IllegalStateException.class, () -> config.s3Presigner(blankSecret));
    }
}
