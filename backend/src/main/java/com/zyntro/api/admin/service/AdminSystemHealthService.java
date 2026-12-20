package com.zyntro.api.admin.service;

import com.zyntro.api.admin.dto.AdminSystemHealthDto;
import com.zyntro.api.admin.dto.AdminSystemHealthDto.ComponentHealthDto;
import com.zyntro.api.media.config.MediaProperties;
import com.zyntro.api.search.config.SearchProperties;
import com.zyntro.api.search.typesense.TypesenseClient;
import org.bson.Document;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.HeadBucketRequest;

import javax.sql.DataSource;
import java.lang.management.ManagementFactory;
import java.sql.Connection;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class AdminSystemHealthService {

    private static final String STATUS_UP = "UP";
    private static final String STATUS_DOWN = "DOWN";
    private static final String STATUS_DISABLED = "DISABLED";
    private static final String STATUS_DEGRADED = "DEGRADED";

    private final ObjectProvider<DataSource> dataSourceProvider;
    private final ObjectProvider<MongoTemplate> mongoTemplateProvider;
    private final ObjectProvider<StringRedisTemplate> redisTemplateProvider;
    private final ObjectProvider<TypesenseClient> typesenseClientProvider;
    private final ObjectProvider<SearchProperties> searchPropertiesProvider;
    private final ObjectProvider<S3Client> s3ClientProvider;
    private final ObjectProvider<MediaProperties> mediaPropertiesProvider;
    private final Environment environment;
    private final String appVersion;

    public AdminSystemHealthService(
            ObjectProvider<DataSource> dataSourceProvider,
            ObjectProvider<MongoTemplate> mongoTemplateProvider,
            ObjectProvider<StringRedisTemplate> redisTemplateProvider,
            ObjectProvider<TypesenseClient> typesenseClientProvider,
            ObjectProvider<SearchProperties> searchPropertiesProvider,
            ObjectProvider<S3Client> s3ClientProvider,
            ObjectProvider<MediaProperties> mediaPropertiesProvider,
            Environment environment,
            @Value("${zyntro.app.version:0.1.0-SNAPSHOT}") String appVersion
    ) {
        this.dataSourceProvider = dataSourceProvider;
        this.mongoTemplateProvider = mongoTemplateProvider;
        this.redisTemplateProvider = redisTemplateProvider;
        this.typesenseClientProvider = typesenseClientProvider;
        this.searchPropertiesProvider = searchPropertiesProvider;
        this.s3ClientProvider = s3ClientProvider;
        this.mediaPropertiesProvider = mediaPropertiesProvider;
        this.environment = environment;
        this.appVersion = appVersion;
    }

    public AdminSystemHealthDto getSystemHealth() {
        Map<String, ComponentHealthDto> components = new LinkedHashMap<>();
        components.put("postgres", checkPostgres());
        components.put("mongodb", checkMongo());
        components.put("redis", checkRedis());
        components.put("typesense", checkTypesense());
        components.put("mediaStorage", checkMediaStorage());

        String overall = computeOverallStatus(components);
        Runtime runtime = Runtime.getRuntime();
        long usedHeap = runtime.totalMemory() - runtime.freeMemory();
        long maxHeap = runtime.maxMemory();
        long uptimeSeconds = Math.max(0L, ManagementFactory.getRuntimeMXBean().getUptime() / 1000L);
        String[] active = environment.getActiveProfiles();
        List<String> profiles = active.length > 0 ? List.of(active) : List.of(environment.getDefaultProfiles());

        return new AdminSystemHealthDto(
                overall,
                appVersion,
                profiles,
                uptimeSeconds,
                usedHeap,
                maxHeap,
                components,
                Instant.now()
        );
    }

    private String computeOverallStatus(Map<String, ComponentHealthDto> components) {
        boolean criticalDown = STATUS_DOWN.equals(components.get("postgres").status())
                || STATUS_DOWN.equals(components.get("mongodb").status())
                || STATUS_DOWN.equals(components.get("redis").status());
        if (criticalDown) {
            return STATUS_DOWN;
        }
        boolean anyNotUp = components.values().stream()
                .anyMatch(c -> !STATUS_UP.equals(c.status()));
        return anyNotUp ? STATUS_DEGRADED : STATUS_UP;
    }

    private ComponentHealthDto checkPostgres() {
        DataSource dataSource = dataSourceProvider.getIfAvailable();
        if (dataSource == null) {
            return new ComponentHealthDto(STATUS_DISABLED, 0L);
        }
        long start = System.nanoTime();
        try (Connection conn = dataSource.getConnection()) {
            boolean valid = conn.isValid(2);
            return new ComponentHealthDto(valid ? STATUS_UP : STATUS_DOWN, elapsedMs(start));
        } catch (Exception ex) {
            return new ComponentHealthDto(STATUS_DOWN, elapsedMs(start));
        }
    }

    private ComponentHealthDto checkMongo() {
        MongoTemplate mongoTemplate = mongoTemplateProvider.getIfAvailable();
        if (mongoTemplate == null) {
            return new ComponentHealthDto(STATUS_DISABLED, 0L);
        }
        long start = System.nanoTime();
        try {
            mongoTemplate.executeCommand(new Document("ping", 1));
            return new ComponentHealthDto(STATUS_UP, elapsedMs(start));
        } catch (Exception ex) {
            return new ComponentHealthDto(STATUS_DOWN, elapsedMs(start));
        }
    }

    private ComponentHealthDto checkRedis() {
        StringRedisTemplate redisTemplate = redisTemplateProvider.getIfAvailable();
        if (redisTemplate == null) {
            return new ComponentHealthDto(STATUS_DISABLED, 0L);
        }
        long start = System.nanoTime();
        try {
            String pong = redisTemplate.execute((RedisConnection conn) -> conn.ping());
            boolean up = pong != null && pong.equalsIgnoreCase("PONG");
            return new ComponentHealthDto(up ? STATUS_UP : STATUS_DOWN, elapsedMs(start));
        } catch (Exception ex) {
            return new ComponentHealthDto(STATUS_DOWN, elapsedMs(start));
        }
    }

    private ComponentHealthDto checkTypesense() {
        SearchProperties props = searchPropertiesProvider.getIfAvailable();
        TypesenseClient client = typesenseClientProvider.getIfAvailable();
        if (props == null || !props.isConfigured() || client == null) {
            return new ComponentHealthDto(STATUS_DISABLED, 0L);
        }
        long start = System.nanoTime();
        try {
            boolean healthy = client.isHealthy();
            return new ComponentHealthDto(healthy ? STATUS_UP : STATUS_DOWN, elapsedMs(start));
        } catch (Exception ex) {
            return new ComponentHealthDto(STATUS_DOWN, elapsedMs(start));
        }
    }

    private ComponentHealthDto checkMediaStorage() {
        S3Client s3Client = s3ClientProvider.getIfAvailable();
        MediaProperties props = mediaPropertiesProvider.getIfAvailable();
        if (s3Client == null || props == null) {
            return new ComponentHealthDto(STATUS_DISABLED, 0L);
        }
        long start = System.nanoTime();
        try {
            s3Client.headBucket(HeadBucketRequest.builder()
                    .bucket(props.bucket())
                    .overrideConfiguration(c -> c
                            .apiCallAttemptTimeout(Duration.ofSeconds(2))
                            .apiCallTimeout(Duration.ofSeconds(2)))
                    .build());
            return new ComponentHealthDto(STATUS_UP, elapsedMs(start));
        } catch (Exception ex) {
            return new ComponentHealthDto(STATUS_DOWN, elapsedMs(start));
        }
    }

    private long elapsedMs(long startNanos) {
        return Math.max(0L, (System.nanoTime() - startNanos) / 1_000_000L);
    }
}
