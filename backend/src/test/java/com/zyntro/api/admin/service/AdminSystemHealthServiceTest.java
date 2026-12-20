package com.zyntro.api.admin.service;

import com.zyntro.api.admin.dto.AdminSystemHealthDto;
import com.zyntro.api.media.config.MediaProperties;
import com.zyntro.api.search.config.SearchProperties;
import com.zyntro.api.search.typesense.TypesenseClient;
import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.HeadBucketRequest;

import javax.sql.DataSource;
import java.sql.Connection;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AdminSystemHealthServiceTest {

    @SuppressWarnings("unchecked")
    private <T> ObjectProvider<T> providerOf(T instance) {
        ObjectProvider<T> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(instance);
        return provider;
    }

    private MediaProperties mediaProps() {
        return new MediaProperties(
                "http://localhost:9000", "http://localhost:9000", "us-east-1", "zyntro-media",
                "k", "s", 300, 5_242_880L, 24,
                List.of("image/jpeg"), List.of("http://localhost:3000"), false, false, 3_600_000L
        );
    }

    private SearchProperties searchProps() {
        return new SearchProperties(true, "http://localhost:8108", "key", "zyntro_products", 2000, 5000, false, null);
    }

    @Test
    void returnsUpWhenAllStoresHealthy() throws Exception {
        DataSource ds = mock(DataSource.class);
        Connection conn = mock(Connection.class);
        when(ds.getConnection()).thenReturn(conn);
        when(conn.isValid(2)).thenReturn(true);

        MongoTemplate mongo = mock(MongoTemplate.class);
        when(mongo.executeCommand(any(Document.class))).thenReturn(new Document("ok", 1));

        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        when(redis.execute(any(RedisCallback.class))).thenReturn("PONG");

        TypesenseClient typesense = mock(TypesenseClient.class);
        when(typesense.isHealthy()).thenReturn(true);

        S3Client s3 = mock(S3Client.class);

        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("prod");
        AdminSystemHealthService service = new AdminSystemHealthService(
                providerOf(ds), providerOf(mongo), providerOf(redis),
                providerOf(typesense), providerOf(searchProps()),
                providerOf(s3), providerOf(mediaProps()),
                env, "1.0.0"
        );

        AdminSystemHealthDto dto = service.getSystemHealth();
        assertEquals("UP", dto.overallStatus());
        assertEquals("UP", dto.components().get("postgres").status());
        assertEquals("UP", dto.components().get("mediaStorage").status());
        assertEquals(List.of("prod"), dto.activeProfiles());
    }

    @Test
    void returnsDegradedWhenOptionalDownOrCriticalDisabledAndRedactsErrors() throws Exception {
        MongoTemplate mongo = mock(MongoTemplate.class);
        when(mongo.executeCommand(any(Document.class))).thenReturn(new Document("ok", 1));

        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        when(redis.execute(any(RedisCallback.class))).thenReturn("PONG");

        TypesenseClient typesense = mock(TypesenseClient.class);
        when(typesense.isHealthy()).thenThrow(new RuntimeException("secret-internal-host:8108 refused"));

        S3Client s3 = mock(S3Client.class);
        when(s3.headBucket(any(HeadBucketRequest.class))).thenThrow(new RuntimeException("s3-secret-endpoint"));

        AdminSystemHealthService service = new AdminSystemHealthService(
                providerOf(null), providerOf(mongo), providerOf(redis),
                providerOf(typesense), providerOf(searchProps()),
                providerOf(s3), providerOf(mediaProps()),
                new MockEnvironment(), "1.0.0"
        );

        AdminSystemHealthDto dto = service.getSystemHealth();
        assertEquals("DEGRADED", dto.overallStatus());
        assertEquals("DISABLED", dto.components().get("postgres").status());
        assertEquals("DOWN", dto.components().get("typesense").status());
        assertEquals("DOWN", dto.components().get("mediaStorage").status());
        assertFalse(dto.toString().contains("secret-internal-host"));
        assertFalse(dto.toString().contains("s3-secret-endpoint"));
    }

    @Test
    void returnsDownWhenCriticalStoreFails() throws Exception {
        DataSource ds = mock(DataSource.class);
        when(ds.getConnection()).thenThrow(new RuntimeException("db unreachable"));

        AdminSystemHealthService service = new AdminSystemHealthService(
                providerOf(ds), providerOf(null), providerOf(null),
                providerOf(null), providerOf(null),
                providerOf(null), providerOf(null),
                new MockEnvironment(), "1.0.0"
        );

        AdminSystemHealthDto dto = service.getSystemHealth();
        assertEquals("DOWN", dto.overallStatus());
        assertEquals("DOWN", dto.components().get("postgres").status());
    }
}
