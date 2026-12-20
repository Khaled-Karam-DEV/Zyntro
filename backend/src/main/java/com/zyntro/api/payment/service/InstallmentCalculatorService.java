package com.zyntro.api.payment.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zyntro.api.catalog.domain.BrandDocument;
import com.zyntro.api.catalog.domain.CategoryDocument;
import com.zyntro.api.catalog.dto.CatalogValidationSupport;
import com.zyntro.api.catalog.repository.BrandRepository;
import com.zyntro.api.catalog.repository.CategoryRepository;
import com.zyntro.api.common.exception.AppException;
import com.zyntro.api.inventory.domain.SkuInventory;
import com.zyntro.api.inventory.repository.SkuInventoryRepository;
import com.zyntro.api.inventory.sync.InventorySyncService;
import com.zyntro.api.payment.config.PaymentProperties;
import com.zyntro.api.payment.domain.InstallmentPlan;
import com.zyntro.api.payment.dto.PaymentDtos.InstallmentCalculationResponseDto;
import com.zyntro.api.payment.dto.PaymentDtos.InstallmentPlanDto;
import com.zyntro.api.payment.dto.PaymentDtos.OrderInstallmentSnapshotDto;
import com.zyntro.api.payment.repository.InstallmentPlanRepository;
import com.zyntro.api.product.domain.ProductDocument;
import com.zyntro.api.product.domain.ProductStatus;
import com.zyntro.api.product.domain.ProductVariant;
import com.zyntro.api.product.repository.ProductRepository;
import com.zyntro.api.product.service.ProductProjectionSupport;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;

@Slf4j
@Service
@RequiredArgsConstructor
public class InstallmentCalculatorService {

    private static final String CACHE_KEY_PREFIX = "zyntro:payment:v1:plans:";
    private static final Pattern SLUG_PATTERN = Pattern.compile("^[a-z0-9]+(?:-[a-z0-9]+)*$");
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private static final BigDecimal TWELVE = BigDecimal.valueOf(12);
    private static final BigDecimal MIN_QUERY_AMOUNT = new BigDecimal("1.00");
    private static final BigDecimal MAX_QUERY_AMOUNT = new BigDecimal("10000000.00");
    private static final BigDecimal ZERO_MONEY = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    private final InstallmentPlanRepository planRepository;
    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final BrandRepository brandRepository;
    private final SkuInventoryRepository skuInventoryRepository;
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final PaymentProperties paymentProperties;

    @Transactional(readOnly = true)
    public InstallmentCalculationResponseDto calculateForAmount(BigDecimal rawAmount, String rawLocale) {
        String locale = CatalogValidationSupport.normalizeLocale(rawLocale);
        BigDecimal principal = clampAmount(rawAmount);
        List<CachedPlan> cachedPlans = loadActivePlansCached(locale);
        return buildCalculationResponse(principal, cachedPlans);
    }

    @Transactional(readOnly = true)
    public InstallmentCalculationResponseDto calculateForProduct(String slug, String rawSku, String rawLocale) {
        String locale = CatalogValidationSupport.normalizeLocale(rawLocale);
        validateProductSlug(slug);

        ProductDocument product = findVisibleProduct(slug);
        ProductVariant variant = resolveVariant(product, rawSku);
        BigDecimal livePrice = scaleMoney(variant.getPrice());
        if (variant.getSku() != null && !variant.getSku().isBlank()) {
            String normalizedSku = InventorySyncService.normalizeSku(variant.getSku());
            livePrice = skuInventoryRepository.findById(normalizedSku)
                    .map(SkuInventory::getPrice)
                    .map(InstallmentCalculatorService::scaleMoney)
                    .orElse(livePrice);
        }
        return calculateForAmount(livePrice, locale);
    }

    @Transactional(readOnly = true)
    public OrderInstallmentSnapshotDto resolveAndValidatePlanSnapshot(
            String rawPlanCode,
            BigDecimal orderGrandTotal,
            String rawLocale
    ) {
        if (rawPlanCode == null || rawPlanCode.isBlank()) {
            throw new AppException(
                    "INSTALLMENT_PLAN_REQUIRED",
                    "Please select an installment plan.",
                    HttpStatus.BAD_REQUEST
            );
        }
        String code = rawPlanCode.trim().toUpperCase(java.util.Locale.ROOT);
        InstallmentPlan plan = planRepository.findByPlanCodeIgnoreCaseAndActiveTrue(code)
                .orElseThrow(() -> new AppException(
                        "INSTALLMENT_PLAN_NOT_FOUND",
                        "Selected installment plan was not found or is inactive.",
                        HttpStatus.NOT_FOUND
                ));

        BigDecimal principal = scaleMoney(orderGrandTotal);
        BigDecimal min = scaleMoney(plan.getMinAmount());
        BigDecimal max = scaleMoney(plan.getMaxAmount());
        if (principal.compareTo(min) < 0 || principal.compareTo(max) > 0) {
            throw new AppException(
                    "INSTALLMENT_PLAN_INELIGIBLE",
                    "Order total must be between " + min.toPlainString() + " and " + max.toPlainString() + " EGP for this plan.",
                    HttpStatus.BAD_REQUEST
            );
        }

        boolean arabic = "ar".equals(CatalogValidationSupport.normalizeLocale(rawLocale));
        InstallmentPlanDto calc = computePlan(principal, toCachedPlan(plan, arabic));
        return new OrderInstallmentSnapshotDto(
                calc.planCode(),
                calc.providerCode(),
                calc.providerName(),
                calc.providerType(),
                calc.tenureMonths(),
                calc.annualInterestRate(),
                calc.downPayment(),
                calc.adminFee(),
                calc.interestTotal(),
                calc.monthlyAmount(),
                calc.totalPayable()
        );
    }

    /**
     * Pure BigDecimal installment calculation formula (Section 2.3):
     * 1. downPayment = round(P * downPaymentPct / 100)
     * 2. financedPrincipal = P - downPayment
     * 3. adminFee = round(financedPrincipal * adminFeePct / 100)
     * 4. interestTotal = round(financedPrincipal * (annualInterestRate / 100) * (tenureMonths / 12))
     * 5. totalFinanced = financedPrincipal + interestTotal + adminFee
     * 6. monthlyAmount = round(totalFinanced / tenureMonths)
     * 7. totalPayable = downPayment + totalFinanced
     */
    public static InstallmentPlanDto computePlan(BigDecimal principalRaw, CachedPlan plan) {
        BigDecimal p = scaleMoney(principalRaw);
        BigDecimal downPaymentPct = scaleMoney(plan.downPaymentPct());
        BigDecimal adminFeePct = scaleMoney(plan.adminFeePct());
        BigDecimal annualRate = (plan.annualInterestRate() == null ? BigDecimal.ZERO : plan.annualInterestRate())
                .setScale(3, RoundingMode.HALF_UP);

        BigDecimal downPayment = p.multiply(downPaymentPct).divide(HUNDRED, 2, RoundingMode.HALF_UP);
        BigDecimal financedPrincipal = p.subtract(downPayment).setScale(2, RoundingMode.HALF_UP);
        BigDecimal adminFee = financedPrincipal.multiply(adminFeePct).divide(HUNDRED, 2, RoundingMode.HALF_UP);
        BigDecimal interestTotal = financedPrincipal
                .multiply(annualRate)
                .multiply(BigDecimal.valueOf(plan.tenureMonths()))
                .divide(HUNDRED.multiply(TWELVE), 2, RoundingMode.HALF_UP);
        BigDecimal totalFinanced = financedPrincipal.add(interestTotal).add(adminFee).setScale(2, RoundingMode.HALF_UP);
        BigDecimal monthlyAmount = totalFinanced.divide(
                BigDecimal.valueOf(plan.tenureMonths()),
                2,
                RoundingMode.HALF_UP
        );
        BigDecimal totalPayable = downPayment.add(totalFinanced).setScale(2, RoundingMode.HALF_UP);
        boolean zeroInterest = annualRate.compareTo(BigDecimal.ZERO) == 0;

        return new InstallmentPlanDto(
                plan.planCode(),
                plan.providerCode(),
                plan.providerName(),
                plan.providerType(),
                plan.tenureMonths(),
                zeroInterest,
                plan.featured(),
                annualRate,
                adminFeePct,
                downPaymentPct,
                downPayment,
                financedPrincipal,
                adminFee,
                interestTotal,
                monthlyAmount,
                totalPayable,
                scaleMoney(plan.minAmount()),
                scaleMoney(plan.maxAmount())
        );
    }

    private InstallmentCalculationResponseDto buildCalculationResponse(
            BigDecimal principal,
            List<CachedPlan> cachedPlans
    ) {
        List<InstallmentPlanDto> eligiblePlans = new ArrayList<>();
        BigDecimal lowestMonthly = null;
        BigDecimal lowestZeroMonthly = null;
        int maxZeroMonths = 0;
        Set<Integer> tenures = new TreeSet<>();

        for (CachedPlan plan : cachedPlans) {
            if (principal.compareTo(scaleMoney(plan.minAmount())) < 0
                    || principal.compareTo(scaleMoney(plan.maxAmount())) > 0) {
                continue;
            }
            InstallmentPlanDto dto = computePlan(principal, plan);
            eligiblePlans.add(dto);
            tenures.add(dto.tenureMonths());
            if (lowestMonthly == null || dto.monthlyAmount().compareTo(lowestMonthly) < 0) {
                lowestMonthly = dto.monthlyAmount();
            }
            if (dto.zeroInterest()) {
                if (lowestZeroMonthly == null || dto.monthlyAmount().compareTo(lowestZeroMonthly) < 0) {
                    lowestZeroMonthly = dto.monthlyAmount();
                }
                if (dto.tenureMonths() > maxZeroMonths) {
                    maxZeroMonths = dto.tenureMonths();
                }
            }
        }

        return new InstallmentCalculationResponseDto(
                principal,
                "EGP",
                !eligiblePlans.isEmpty(),
                lowestMonthly,
                lowestZeroMonthly,
                maxZeroMonths,
                new ArrayList<>(tenures),
                eligiblePlans
        );
    }

    private List<CachedPlan> loadActivePlansCached(String locale) {
        String key = CACHE_KEY_PREFIX + locale;
        try {
            String cached = redisTemplate.opsForValue().get(key);
            if (cached != null && !cached.isBlank()) {
                return objectMapper.readValue(cached, new TypeReference<List<CachedPlan>>() {});
            }
        } catch (DataAccessException ex) {
            log.debug("Redis read failed for installment plans cache: {}", ex.getMessage());
        } catch (Exception ex) {
            log.debug("Failed to deserialize cached installment plans: {}", ex.getMessage());
        }

        boolean arabic = "ar".equals(locale);
        List<CachedPlan> plans = planRepository.findByActiveTrueOrderBySortOrderAsc().stream()
                .map(p -> toCachedPlan(p, arabic))
                .toList();

        if (!plans.isEmpty()) {
            try {
                String json = objectMapper.writeValueAsString(plans);
                redisTemplate.opsForValue().set(key, json, Duration.ofSeconds(paymentProperties.plansCacheTtlSeconds()));
            } catch (DataAccessException ex) {
                log.debug("Redis write failed for installment plans cache: {}", ex.getMessage());
            } catch (Exception ex) {
                log.debug("Failed to serialize installment plans cache: {}", ex.getMessage());
            }
        }
        return plans;
    }

    public void evictPlansCache() {
        try {
            redisTemplate.delete(List.of(CACHE_KEY_PREFIX + "en", CACHE_KEY_PREFIX + "ar"));
        } catch (DataAccessException ex) {
            log.debug("Redis eviction failed for installment plans cache: {}", ex.getMessage());
        }
    }

    private ProductDocument findVisibleProduct(String slug) {
        ProductDocument product = productRepository.findBySlug(slug)
                .orElseThrow(() -> new AppException("PRODUCT_NOT_FOUND", "Product not found.", HttpStatus.NOT_FOUND));
        if (product.getStatus() != ProductStatus.PUBLISHED) {
            throw new AppException("PRODUCT_NOT_FOUND", "Product not found.", HttpStatus.NOT_FOUND);
        }
        if (product.getBrandId() == null || product.getCategoryId() == null) {
            throw new AppException("PRODUCT_NOT_FOUND", "Product not found.", HttpStatus.NOT_FOUND);
        }
        BrandDocument brand = brandRepository.findById(product.getBrandId()).orElse(null);
        if (brand == null || !brand.isActive()) {
            throw new AppException("PRODUCT_NOT_FOUND", "Product not found.", HttpStatus.NOT_FOUND);
        }
        Map<String, CategoryDocument> categoryMap = ProductProjectionSupport.loadCategoryMapWithAncestors(
                categoryRepository, Set.of(product.getCategoryId())
        );
        CategoryDocument cat = categoryMap.get(product.getCategoryId());
        if (!ProductProjectionSupport.isCategoryHierarchyActive(cat, categoryMap)) {
            throw new AppException("PRODUCT_NOT_FOUND", "Product not found.", HttpStatus.NOT_FOUND);
        }
        return product;
    }

    private static ProductVariant resolveVariant(ProductDocument product, String rawSku) {
        List<ProductVariant> active = ProductProjectionSupport.activeVariantsOf(product);
        if (active.isEmpty()) {
            throw new AppException("PRODUCT_NOT_FOUND", "Product has no active variants.", HttpStatus.NOT_FOUND);
        }
        if (rawSku != null && !rawSku.isBlank()) {
            String normalized = InventorySyncService.normalizeSku(rawSku);
            return active.stream()
                    .filter(v -> v.getSku() != null && InventorySyncService.normalizeSku(v.getSku()).equals(normalized))
                    .findFirst()
                    .orElseThrow(() -> new AppException("SKU_NOT_FOUND", "Variant SKU not found for product.", HttpStatus.NOT_FOUND));
        }
        return active.stream()
                .filter(v -> v.isDefaultVariant() && v.getStockQuantity() > 0)
                .findFirst()
                .or(() -> active.stream().filter(ProductVariant::isDefaultVariant).findFirst())
                .orElse(active.get(0));
    }

    public static void validateProductSlug(String slug) {
        if (slug == null || slug.length() > 160 || !SLUG_PATTERN.matcher(slug).matches()) {
            throw new AppException("PRODUCT_NOT_FOUND", "Product not found.", HttpStatus.NOT_FOUND);
        }
    }

    private static BigDecimal clampAmount(BigDecimal raw) {
        if (raw == null || raw.compareTo(MIN_QUERY_AMOUNT) < 0) {
            throw new AppException("INVALID_AMOUNT", "Amount must be at least 1.00 EGP.", HttpStatus.BAD_REQUEST);
        }
        if (raw.compareTo(MAX_QUERY_AMOUNT) > 0) {
            return MAX_QUERY_AMOUNT;
        }
        return scaleMoney(raw);
    }

    private static CachedPlan toCachedPlan(InstallmentPlan p, boolean arabic) {
        String name = arabic
                ? CatalogValidationSupport.fallbackText(p.getProviderNameAr(), p.getProviderNameEn())
                : p.getProviderNameEn();
        return new CachedPlan(
                p.getPlanCode(),
                p.getProviderCode(),
                name,
                p.getProviderType(),
                p.getTenureMonths(),
                p.getAnnualInterestRate(),
                p.getAdminFeePct(),
                p.getDownPaymentPct(),
                p.getMinAmount(),
                p.getMaxAmount(),
                p.isFeatured()
        );
    }

    private static BigDecimal scaleMoney(BigDecimal val) {
        return (val == null ? ZERO_MONEY : val).setScale(2, RoundingMode.HALF_UP);
    }

    public record CachedPlan(
            String planCode,
            String providerCode,
            String providerName,
            String providerType,
            int tenureMonths,
            BigDecimal annualInterestRate,
            BigDecimal adminFeePct,
            BigDecimal downPaymentPct,
            BigDecimal minAmount,
            BigDecimal maxAmount,
            boolean featured
    ) {
    }
}
