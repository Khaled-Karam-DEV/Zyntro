package com.zyntro.api.search.ratelimit;

import com.zyntro.api.common.exception.AppException;
import com.zyntro.api.search.config.SearchProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.List;

/** IP-based fixed-window Redis rate limiter for public search and suggest endpoints (fails open if Redis is down). */
@Slf4j
@Service
public class RedisSearchRateLimiter implements SearchRateLimiter {

    private static final String KEY_PREFIX = "zyntro:rl:search:";
    private static final Duration WINDOW = Duration.ofMinutes(1);

    private static final DefaultRedisScript<Long> INCREMENT_WITH_TTL_SCRIPT = new DefaultRedisScript<>(
            """
            local count = redis.call('INCR', KEYS[1])
            if count == 1 or redis.call('TTL', KEYS[1]) == -1 then
              redis.call('EXPIRE', KEYS[1], tonumber(ARGV[1]))
            end
            return count
            """,
            Long.class
    );

    private final SearchProperties searchProperties;
    private final StringRedisTemplate redisTemplate;

    public RedisSearchRateLimiter(SearchProperties searchProperties) {
        this(searchProperties, null);
    }

    @Autowired
    public RedisSearchRateLimiter(
            SearchProperties searchProperties,
            @Autowired(required = false) StringRedisTemplate redisTemplate
    ) {
        this.searchProperties = searchProperties;
        this.redisTemplate = redisTemplate;
    }

    @Override
    public void checkIpLimit(String endpointKey, String clientIp) {
        if (redisTemplate == null || clientIp == null || clientIp.isBlank()) {
            return;
        }
        int limit = "suggest".equals(endpointKey)
                ? searchProperties.rateLimit().suggestPerMinute()
                : searchProperties.rateLimit().searchPerMinute();
        String key = KEY_PREFIX + endpointKey + ":" + clientIp.trim();
        Long count;
        try {
            count = redisTemplate.execute(
                    INCREMENT_WITH_TTL_SCRIPT,
                    List.of(key),
                    String.valueOf(WINDOW.toSeconds())
            );
        } catch (RuntimeException ex) {
            log.warn("Redis search rate limiter unavailable, allowing request: {}", ex.getMessage());
            return;
        }

        if (count != null && count > limit) {
            throw new AppException(
                    "SEARCH_RATE_LIMITED",
                    "Too many search requests from this IP. Please try again shortly.",
                    HttpStatus.TOO_MANY_REQUESTS
            );
        }
    }
}
