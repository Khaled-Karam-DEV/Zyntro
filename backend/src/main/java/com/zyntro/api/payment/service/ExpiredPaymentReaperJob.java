package com.zyntro.api.payment.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "zyntro.payment.reaper-enabled", havingValue = "true", matchIfMissing = true)
public class ExpiredPaymentReaperJob {

    private static final String LOCK_KEY = "zyntro:lock:expired-payment-reaper";
    private static final Duration LOCK_TTL = Duration.ofSeconds(45);
    private static final int BATCH_SIZE = 50;
    private static final DefaultRedisScript<Long> UNLOCK_SCRIPT = new DefaultRedisScript<>(
            "if redis.call('get', KEYS[1]) == ARGV[1] then return redis.call('del', KEYS[1]) else return 0 end",
            Long.class
    );

    private final StringRedisTemplate redisTemplate;
    private final PaymentExpiryService paymentExpiryService;

    @Scheduled(fixedDelayString = "${zyntro.payment.reaper-interval-ms:60000}", initialDelay = 30000)
    public void reapExpiredReservations() {
        String token = UUID.randomUUID().toString();
        Boolean acquired;
        try {
            acquired = redisTemplate.opsForValue().setIfAbsent(LOCK_KEY, token, LOCK_TTL);
        } catch (DataAccessException ex) {
            log.debug("Expired payment reaper skipped (Redis unavailable): {}", ex.getMessage());
            return;
        }
        if (!Boolean.TRUE.equals(acquired)) {
            return;
        }

        try {
            Instant now = Instant.now();
            List<UUID> dueIds = paymentExpiryService.findDueExpiredOrderIds(now, BATCH_SIZE);
            int expiredCount = 0;
            for (UUID orderId : dueIds) {
                try {
                    if (paymentExpiryService.expireOrderById(orderId, now)) {
                        expiredCount++;
                    }
                } catch (RuntimeException ex) {
                    log.warn("Failed to expire order {}: {}", orderId, ex.getMessage());
                }
            }
            if (expiredCount > 0) {
                log.info("Expired payment reaper released {} overdue reservation(s).", expiredCount);
            }
        } finally {
            try {
                redisTemplate.execute(UNLOCK_SCRIPT, List.of(LOCK_KEY), token);
            } catch (DataAccessException ex) {
                log.debug("Failed to release reaper lock: {}", ex.getMessage());
            }
        }
    }
}
