package com.zyntro.api.media.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;
import software.amazon.awssdk.auth.credentials.AnonymousCredentialsProvider;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

import java.net.URI;

/** Configures path-style S3 client and presigner for local MinIO and production Cloudflare R2 / S3. */
@Configuration
public class MediaStorageConfig {

    @Bean(destroyMethod = "close")
    public S3Client s3Client(MediaProperties props) {
        return S3Client.builder()
                .endpointOverride(URI.create(props.endpoint()))
                .region(Region.of(props.region()))
                .credentialsProvider(resolveCredentials(props))
                .serviceConfiguration(S3Configuration.builder().pathStyleAccessEnabled(true).build())
                .build();
    }

    @Bean(destroyMethod = "close")
    public S3Presigner s3Presigner(MediaProperties props) {
        String presignBase = StringUtils.hasText(props.publicBaseUrl()) ? props.publicBaseUrl() : props.endpoint();
        return S3Presigner.builder()
                .endpointOverride(URI.create(presignBase))
                .region(Region.of(props.region()))
                .credentialsProvider(resolveCredentials(props))
                .serviceConfiguration(S3Configuration.builder().pathStyleAccessEnabled(true).build())
                .build();
    }

    private AwsCredentialsProvider resolveCredentials(MediaProperties props) {
        if (StringUtils.hasText(props.accessKey()) && StringUtils.hasText(props.secretKey())) {
            return StaticCredentialsProvider.create(
                    AwsBasicCredentials.create(props.accessKey().trim(), props.secretKey())
            );
        }
        return AnonymousCredentialsProvider.create();
    }
}
