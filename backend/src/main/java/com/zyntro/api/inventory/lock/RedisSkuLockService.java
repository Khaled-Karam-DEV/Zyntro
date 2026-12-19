package com.zyntro.api.inventory.lock;

import com.zyntro.api.inventory.config.InventoryProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.TreeSet;
import java.util.UUID;

/**
 * Short-lived distributed Redis lock acquired in deterministic sorted SKU order to minimize
 * contention during simultaneous checkouts. Falls back gracefully if Redis is unreachable because
 * PostgreSQL atomic conditional UPDATE enforces strict ACID non-negative inventory guarantees.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RedisSkuLockService implements SkuLockService {

    private static final String LOCK_PREFIX = "zyntro:lock:sku:";
    private static final DefaultRedisScript<Long> RELEASE_SCRIPT = new DefaultRedisScript<>(
            "if redis.call('get', KEYS[1]) == ARGV[1] then return redis.call('del', KEYS[1]) else return 0 end",
            Long.class
    );

    private final StringRedisTemplate redisTemplate;
    private final InventoryProperties properties;

    @Override
    public LockHandle acquireSortedLocks(Collection<String> skus) {
        if (skus == null || skus.isEmpty()) {
            return () -> {};
        }
        TreeSet<String> sorted = new TreeSet<>();
        for (String sku : skus) {
            if (sku != null && !sku.isBlank()) {
                sorted.add(sku.trim().toUpperCase(Locale.ROOT));
            }
        }
        Duration ttl = Duration.ofSeconds(properties.lockTtlSeconds());
        List<Acquired> acquired = new ArrayList<>(sorted.size());
        for (String sku : sorted) {
            String key = LOCK_PREFIX + sku;
            String token = UUID.randomUUID().toString();
            try {
                Boolean ok = redisTemplate.opsForValue().setIfAbsent(key, token, ttl);
                if (Boolean.TRUE.equals(ok)) {
                    acquired.add(new Acquired(key, token));
                }
            } catch (DataAccessException ex) {
                log.debug("Redis SKU lock skipped for {} due to Redis error: {}", sku, ex.getMessage());
            }
        }
        return () -> {
            for (int i = acquired.size() - 1; i >= 0; i--) {
                Acquired lock = acquired.get(i);
                try {
                    redisTemplate.execute(RELEASE_SCRIPT, Collections.singletonList(lock.key()), lock.token());
                } catch (DataAccessException ex) {
                    log.debug("Redis SKU lock release skipped for {}: {}", lock.key(), ex.getMessage());
                }
            }
        };
    }

    private record Acquired(String key, String token) {
    }
}
