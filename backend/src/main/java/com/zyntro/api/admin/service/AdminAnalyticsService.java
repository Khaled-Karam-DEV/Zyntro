package com.zyntro.api.admin.service;

import com.zyntro.api.admin.dto.AdminDtos.AdminAnalyticsOverviewDto;
import com.zyntro.api.admin.dto.AdminDtos.DailyAnalyticsPointDto;
import com.zyntro.api.admin.dto.AdminDtos.TopSkuMetricDto;
import com.zyntro.api.auth.domain.Role;
import com.zyntro.api.inventory.repository.SkuInventoryRepository;
import com.zyntro.api.order.repository.OrderItemRepository;
import com.zyntro.api.order.repository.OrderRepository;
import com.zyntro.api.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class AdminAnalyticsService {

    public static final int MIN_DAYS = 1;
    public static final int MAX_DAYS = 90;
    public static final int DEFAULT_LOW_STOCK_THRESHOLD = 5;

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final SkuInventoryRepository skuInventoryRepository;
    private final UserRepository userRepository;

    @Transactional(readOnly = true)
    public AdminAnalyticsOverviewDto getOverview(int rawDays) {
        int days = clampDays(rawDays);
        LocalDate todayUtc = LocalDate.now(ZoneOffset.UTC);
        LocalDate startDate = todayUtc.minusDays(days - 1L);
        Instant since = startDate.atStartOfDay(ZoneOffset.UTC).toInstant();

        long totalOrders = 0L;
        BigDecimal totalGmvEgp = zeroMoney();
        long pendingConfirmationOrders = 0L;
        long awaitingPaymentOrders = 0L;
        long deliveredOrders = 0L;
        long cancelledOrders = 0L;
        long paidOnlineOrders = 0L;

        List<Object[]> summaryRows = orderRepository.summarizeAnalyticsSince(since);
        if (summaryRows != null && !summaryRows.isEmpty() && summaryRows.get(0) != null) {
            Object[] row = summaryRows.get(0);
            totalOrders = toLong(row[0]);
            totalGmvEgp = toMoney(row[1]);
            pendingConfirmationOrders = toLong(row[2]);
            awaitingPaymentOrders = toLong(row[3]);
            deliveredOrders = toLong(row[4]);
            cancelledOrders = toLong(row[5]);
            paidOnlineOrders = toLong(row[6]);
        }

        Map<String, DailyAnalyticsPointDto> byDay = new LinkedHashMap<>();
        for (int i = 0; i < days; i++) {
            String key = startDate.plusDays(i).toString();
            byDay.put(key, new DailyAnalyticsPointDto(key, 0L, zeroMoney()));
        }

        List<Object[]> dailyRows = orderRepository.aggregateDailyAnalyticsSince(since);
        if (dailyRows != null) {
            for (Object[] row : dailyRows) {
                if (row == null || row[0] == null) {
                    continue;
                }
                String dayKey = String.valueOf(row[0]);
                if (byDay.containsKey(dayKey)) {
                    byDay.put(dayKey, new DailyAnalyticsPointDto(dayKey, toLong(row[1]), toMoney(row[2])));
                }
            }
        }

        List<TopSkuMetricDto> topSkus = new ArrayList<>();
        List<Object[]> skuRows = orderItemRepository.findTopSkusSince(since);
        if (skuRows != null) {
            for (Object[] row : skuRows) {
                if (row == null || row[0] == null) {
                    continue;
                }
                topSkus.add(new TopSkuMetricDto(
                        String.valueOf(row[0]),
                        row[1] != null ? String.valueOf(row[1]) : "",
                        row[2] != null ? String.valueOf(row[2]) : "",
                        toLong(row[3]),
                        toMoney(row[4])
                ));
            }
        }

        long lowStockSkuCount = skuInventoryRepository.countByActiveTrueAndAvailableQtyLessThanEqual(DEFAULT_LOW_STOCK_THRESHOLD);
        long activeCustomersCount = userRepository.countByRoleAndDeletedFalse(Role.CUSTOMER);

        return new AdminAnalyticsOverviewDto(
                days,
                totalGmvEgp,
                totalOrders,
                pendingConfirmationOrders,
                awaitingPaymentOrders,
                deliveredOrders,
                cancelledOrders,
                paidOnlineOrders,
                lowStockSkuCount,
                activeCustomersCount,
                new ArrayList<>(byDay.values()),
                topSkus
        );
    }

    public static int clampDays(int rawDays) {
        return Math.max(MIN_DAYS, Math.min(rawDays, MAX_DAYS));
    }

    private static long toLong(Object val) {
        if (val == null) {
            return 0L;
        }
        if (val instanceof Number num) {
            return num.longValue();
        }
        return Long.parseLong(String.valueOf(val));
    }

    private static BigDecimal toMoney(Object val) {
        if (val == null) {
            return zeroMoney();
        }
        if (val instanceof BigDecimal bd) {
            return bd.setScale(2, RoundingMode.HALF_UP);
        }
        return new BigDecimal(String.valueOf(val)).setScale(2, RoundingMode.HALF_UP);
    }

    private static BigDecimal zeroMoney() {
        return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    }
}
