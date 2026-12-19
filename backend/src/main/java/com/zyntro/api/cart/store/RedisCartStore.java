package com.zyntro.api.cart.store;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zyntro.api.cart.config.CartProperties;
import com.zyntro.api.common.exception.AppException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.Duration;

@Slf4j
@Service
@RequiredArgsConstructor
public class RedisCartStore implements CartStore {

    private static final String USER_PREFIX = "zyntro:cart:user:";
    private static final String GUEST_PREFIX = "zyntro:cart:guest:";

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final CartProperties properties;

    @Override
    public StoredCart loadUserCart(String userId) {
        return load(USER_PREFIX + userId);
    }

    @Override
    public void saveUserCart(String userId, StoredCart cart) {
        save(USER_PREFIX + userId, cart, Duration.ofDays(properties.userTtlDays()));
    }

    @Override
    public void deleteUserCart(String userId) {
        delete(USER_PREFIX + userId);
    }

    @Override
    public StoredCart loadGuestCart(String guestToken) {
        return load(GUEST_PREFIX + guestToken);
    }

    @Override
    public void saveGuestCart(String guestToken, StoredCart cart) {
        save(GUEST_PREFIX + guestToken, cart, Duration.ofDays(properties.guestTtlDays()));
    }

    @Override
    public void deleteGuestCart(String guestToken) {
        delete(GUEST_PREFIX + guestToken);
    }

    private StoredCart load(String key) {
        try {
            String raw = redisTemplate.opsForValue().get(key);
            if (raw == null || raw.isBlank()) {
                return StoredCart.empty();
            }
            return objectMapper.readValue(raw, StoredCart.class);
        } catch (DataAccessException ex) {
            log.error("Failed to read cart from Redis ({}): {}", key, ex.getMessage());
            throw new AppException("CART_STORAGE_UNAVAILABLE", "Cart service is temporarily unavailable.", HttpStatus.SERVICE_UNAVAILABLE);
        } catch (JsonProcessingException ex) {
            log.warn("Corrupted cart payload in Redis ({}), resetting cart.", key);
            delete(key);
            return StoredCart.empty();
        }
    }

    private void save(String key, StoredCart cart, Duration ttl) {
        try {
            String json = objectMapper.writeValueAsString(cart);
            redisTemplate.opsForValue().set(key, json, ttl);
        } catch (DataAccessException ex) {
            log.error("Failed to save cart to Redis ({}): {}", key, ex.getMessage());
            throw new AppException("CART_STORAGE_UNAVAILABLE", "Cart service is temporarily unavailable.", HttpStatus.SERVICE_UNAVAILABLE);
        } catch (JsonProcessingException ex) {
            throw new AppException("CART_SERIALIZATION_ERROR", "Unable to store cart state.", HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    private void delete(String key) {
        try {
            redisTemplate.delete(key);
        } catch (DataAccessException ex) {
            log.warn("Failed to delete cart key from Redis ({}): {}", key, ex.getMessage());
        }
    }
}
