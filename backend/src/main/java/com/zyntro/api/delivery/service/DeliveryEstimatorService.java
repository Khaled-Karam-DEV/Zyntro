package com.zyntro.api.delivery.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.zyntro.api.catalog.domain.BrandDocument;
import com.zyntro.api.catalog.domain.CategoryDocument;
import com.zyntro.api.catalog.dto.CatalogValidationSupport;
import com.zyntro.api.catalog.repository.BrandRepository;
import com.zyntro.api.catalog.repository.CategoryRepository;
import com.zyntro.api.common.exception.AppException;
import com.zyntro.api.delivery.cache.DeliveryCacheService;
import com.zyntro.api.delivery.domain.DeliveryZone;
import com.zyntro.api.delivery.domain.FulfillmentType;
import com.zyntro.api.delivery.domain.Governorate;
import com.zyntro.api.delivery.domain.PickupStatus;
import com.zyntro.api.delivery.domain.StoreBranch;
import com.zyntro.api.delivery.dto.DeliveryDtos.DeliveryEstimateDto;
import com.zyntro.api.delivery.dto.DeliveryDtos.DeliveryZoneDto;
import com.zyntro.api.delivery.dto.DeliveryDtos.DeliveryZonesResponseDto;
import com.zyntro.api.delivery.dto.DeliveryDtos.GovernorateWithZonesDto;
import com.zyntro.api.delivery.dto.DeliveryDtos.NearestZoneDto;
import com.zyntro.api.delivery.dto.DeliveryDtos.PickupStoreDto;
import com.zyntro.api.delivery.dto.DeliveryDtos.PickupStoresResponseDto;
import com.zyntro.api.delivery.dto.DeliveryDtos.ReturnFaqDto;
import com.zyntro.api.delivery.dto.DeliveryDtos.ReturnPolicyDto;
import com.zyntro.api.delivery.repository.DeliveryZoneRepository;
import com.zyntro.api.delivery.repository.StoreBranchRepository;
import com.zyntro.api.delivery.service.DeliveryCalendarSupport.EtaWindow;
import com.zyntro.api.product.domain.ProductDocument;
import com.zyntro.api.product.domain.ProductStatus;
import com.zyntro.api.product.domain.ProductVariant;
import com.zyntro.api.product.repository.ProductRepository;
import com.zyntro.api.product.service.ProductProjectionSupport;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.zip.CRC32;

@Service
@RequiredArgsConstructor
public class DeliveryEstimatorService {

    static final String DEFAULT_ZONE_CODE = "cairo-nasr-city";
    static final int MAX_QUANTITY = 20;
    static final int MAX_SLUG_LENGTH = 140;
    static final int MAX_SKU_LENGTH = 100;
    static final int MAX_GOV_CODE_LENGTH = 40;
    private static final Pattern SLUG_PATTERN = Pattern.compile("^[a-z0-9]+(?:-[a-z0-9]+)*$");
    private static final BigDecimal ZERO_MONEY = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    private static final BigDecimal LARGE_TV_THRESHOLD_INCH = BigDecimal.valueOf(65);
    private static final Set<String> HEAVY_CATEGORY_SLUGS = Set.of("refrigerators", "inverter-fridges");
    private static final Set<String> FLAGSHIP_REGIONS = Set.of("GREATER_CAIRO", "ALEXANDRIA");

    private static final TypeReference<DeliveryZonesResponseDto> ZONES_TYPE = new TypeReference<>() {
    };
    private static final TypeReference<List<CachedBranch>> BRANCHES_TYPE = new TypeReference<>() {
    };

    private final DeliveryZoneRepository deliveryZoneRepository;
    private final StoreBranchRepository storeBranchRepository;
    private final DeliveryCacheService deliveryCacheService;
    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final BrandRepository brandRepository;
    private final Clock deliveryClock;

    public record CachedBranch(
            UUID id,
            String code,
            String governorateCode,
            String governorateName,
            String region,
            UUID zoneId,
            String address,
            String name,
            String phone,
            String workingHours,
            BigDecimal latitude,
            BigDecimal longitude,
            boolean heavyPickupEnabled,
            int sortOrder
    ) {
    }

    private record ResolvedProductVariant(
            ProductDocument product,
            ProductVariant variant,
            boolean heavyAppliance
    ) {
    }

    public record CartShippingItem(boolean heavyAppliance) {
    }

    public record CartDeliveryEstimate(
            FulfillmentType fulfillmentType,
            DeliveryZoneDto zone,
            UUID pickupBranchId,
            String pickupBranchCode,
            String pickupBranchName,
            String pickupBranchAddress,
            boolean hasHeavyAppliance,
            boolean deliveryAvailable,
            String unavailableReason,
            BigDecimal shippingFee,
            boolean freeShipping,
            BigDecimal amountForFreeShipping,
            String estimatedWindowText,
            LocalDate earliestDate,
            LocalDate latestDate
    ) {
    }

    @Transactional(readOnly = true)
    public CartDeliveryEstimate estimateCartDelivery(
            UUID zoneId,
            UUID pickupBranchId,
            FulfillmentType fulfillmentType,
            List<CartShippingItem> items,
            BigDecimal discountedSubtotal,
            String rawLocale
    ) {
        String locale = CatalogValidationSupport.normalizeLocale(rawLocale);
        boolean arabic = "ar".equals(locale);
        FulfillmentType effectiveType = fulfillmentType == null ? FulfillmentType.HOME_DELIVERY : fulfillmentType;
        boolean hasHeavy = items != null && items.stream().anyMatch(CartShippingItem::heavyAppliance);
        BigDecimal safeSubtotal = scaleMoney(discountedSubtotal);

        if (effectiveType == FulfillmentType.STORE_PICKUP) {
            if (pickupBranchId == null) {
                return new CartDeliveryEstimate(
                        FulfillmentType.STORE_PICKUP,
                        null,
                        null,
                        null,
                        null,
                        null,
                        hasHeavy,
                        true,
                        null,
                        ZERO_MONEY,
                        true,
                        ZERO_MONEY,
                        arabic ? "جاهز للاستلام من الفرع (مجاناً)" : "Store Pickup (Free)",
                        null,
                        null
                );
            }
            StoreBranch branch = storeBranchRepository.findById(pickupBranchId)
                    .filter(StoreBranch::isActive)
                    .orElseThrow(() -> new AppException(
                            "PICKUP_BRANCH_NOT_FOUND",
                            "Selected store pickup branch was not found.",
                            HttpStatus.NOT_FOUND
                    ));
            boolean available = !hasHeavy || branch.isHeavyPickupEnabled();
            String reason = available ? null : (arabic
                    ? "هذا الفرع لا يدعم استلام الأجهزة الكبيرة. اختر فرعاً آخر."
                    : "This branch does not support heavy appliance pickup. Please choose another branch.");
            String branchName = arabic
                    ? CatalogValidationSupport.fallbackText(branch.getNameAr(), branch.getNameEn())
                    : branch.getNameEn();
            String branchAddress = arabic
                    ? CatalogValidationSupport.fallbackText(branch.getAddressAr(), branch.getAddressEn())
                    : branch.getAddressEn();
            return new CartDeliveryEstimate(
                    FulfillmentType.STORE_PICKUP,
                    null,
                    branch.getId(),
                    branch.getCode(),
                    branchName,
                    branchAddress,
                    hasHeavy,
                    available,
                    reason,
                    ZERO_MONEY,
                    true,
                    ZERO_MONEY,
                    available
                            ? (arabic ? "جاهز للاستلام خلال ساعتين إلى يومين عمل" : "Ready for pickup in 2 hours – 2 business days")
                            : null,
                    null,
                    null
            );
        }

        if (zoneId == null) {
            return new CartDeliveryEstimate(
                    FulfillmentType.HOME_DELIVERY,
                    null,
                    null,
                    null,
                    null,
                    null,
                    hasHeavy,
                    false,
                    arabic ? "اختر منطقة التوصيل لحساب رسوم الشحن." : "Select a delivery zone to calculate shipping.",
                    null,
                    false,
                    null,
                    null,
                    null,
                    null
            );
        }

        DeliveryZone zoneEntity = deliveryZoneRepository.findActiveByIdWithGovernorate(zoneId)
                .orElseThrow(() -> new AppException(
                        "DELIVERY_ZONE_NOT_FOUND",
                        "Selected delivery zone was not found.",
                        HttpStatus.NOT_FOUND
                ));
        DeliveryZoneDto zone = toZoneDto(zoneEntity, arabic);

        if (!zone.homeDeliverySupported()) {
            return new CartDeliveryEstimate(
                    FulfillmentType.HOME_DELIVERY, zone, null, null, null, null,
                    hasHeavy, false,
                    arabic
                            ? "التوصيل المنزلي غير متاح لهذه المنطقة — يمكنك الاستلام من الفرع."
                            : "Home delivery is not available to this area — Store Pickup is available.",
                    null, false, null, null, null, null
            );
        }
        if (hasHeavy && !zone.heavyDeliverySupported()) {
            return new CartDeliveryEstimate(
                    FulfillmentType.HOME_DELIVERY, zone, null, null, null, null,
                    true, false,
                    arabic
                            ? "شحن الأجهزة الكبيرة غير متاح لهذه المنطقة — يمكنك الاستلام من الفرع."
                            : "Heavy appliance delivery is not available to this remote area — Store Pickup is available.",
                    null, false, null, null, null, null
            );
        }

        BigDecimal baseFee = scaleMoney(zone.baseShippingFee());
        BigDecimal heavySurcharge = hasHeavy ? scaleMoney(zone.heavyApplianceSurcharge()) : ZERO_MONEY;
        BigDecimal threshold = zone.freeShippingThreshold() != null ? scaleMoney(zone.freeShippingThreshold()) : null;
        BigDecimal shippingFee;
        boolean freeShipping = false;
        BigDecimal amountForFree = null;

        if (hasHeavy) {
            // Heavy-appliance surcharge is charged once per order when any cart item is heavy.
            shippingFee = baseFee.add(heavySurcharge).setScale(2, RoundingMode.HALF_UP);
        } else if (threshold != null && safeSubtotal.compareTo(threshold) >= 0) {
            shippingFee = ZERO_MONEY;
            freeShipping = true;
            amountForFree = ZERO_MONEY;
        } else {
            shippingFee = baseFee;
            if (threshold != null) {
                amountForFree = threshold.subtract(safeSubtotal).max(ZERO_MONEY).setScale(2, RoundingMode.HALF_UP);
            }
        }

        int extraDays = hasHeavy ? Math.max(0, zone.heavyExtraDays()) : 0;
        EtaWindow eta = DeliveryCalendarSupport.computeEtaWindow(
                deliveryClock,
                zone.minEtaDays() + extraDays,
                zone.maxEtaDays() + extraDays,
                arabic
        );
        return new CartDeliveryEstimate(
                FulfillmentType.HOME_DELIVERY,
                zone,
                null,
                null,
                null,
                null,
                hasHeavy,
                true,
                null,
                shippingFee,
                freeShipping,
                amountForFree,
                eta.formattedWindow(),
                eta.earliestDate(),
                eta.latestDate()
        );
    }

    public boolean isHeavyAppliance(
            ProductDocument product,
            CategoryDocument leafCategory,
            Map<String, CategoryDocument> categoryMap
    ) {
        return evaluateHeavyAppliance(product, leafCategory, categoryMap);
    }

    @Transactional(readOnly = true)
    public List<CachedBranch> listActiveBranches(String rawLocale) {
        String locale = CatalogValidationSupport.normalizeLocale(rawLocale);
        boolean arabic = "ar".equals(locale);
        return deliveryCacheService.getOrLoad(
                "branches:" + locale,
                BRANCHES_TYPE,
                () -> loadBranchesFromDb(arabic)
        );
    }

    @Transactional(readOnly = true)
    public DeliveryZonesResponseDto getZonesTree(String rawLocale) {
        String locale = CatalogValidationSupport.normalizeLocale(rawLocale);
        boolean arabic = "ar".equals(locale);
        return deliveryCacheService.getOrLoad(
                "zones:" + locale,
                ZONES_TYPE,
                () -> loadZonesTreeFromDb(arabic)
        );
    }

    @Transactional(readOnly = true)
    public NearestZoneDto findNearestZone(double lat, double lng, String rawLocale) {
        DeliveryGeoSupport.validateEarthCoordinates(lat, lng);
        if (!DeliveryGeoSupport.isWithinEgypt(lat, lng)) {
            return new NearestZoneDto(false, null, null);
        }

        DeliveryZonesResponseDto tree = getZonesTree(rawLocale);
        DeliveryZoneDto nearest = null;
        double bestDistance = Double.MAX_VALUE;

        for (GovernorateWithZonesDto gov : tree.governorates()) {
            for (DeliveryZoneDto zone : gov.zones()) {
                double dist = DeliveryGeoSupport.distanceKm(
                        lat,
                        lng,
                        zone.centerLat().doubleValue(),
                        zone.centerLng().doubleValue()
                );
                if (dist < bestDistance) {
                    bestDistance = dist;
                    nearest = zone;
                }
            }
        }
        if (nearest == null) {
            return new NearestZoneDto(false, null, null);
        }
        return new NearestZoneDto(true, bestDistance, nearest);
    }

    @Transactional(readOnly = true)
    public DeliveryEstimateDto estimateDelivery(
            UUID zoneId,
            String rawProductSlug,
            String rawSku,
            int quantity,
            String rawLocale
    ) {
        if (quantity < 1 || quantity > MAX_QUANTITY) {
            throw new AppException(
                    "INVALID_QUANTITY",
                    "Quantity must be between 1 and " + MAX_QUANTITY + ".",
                    HttpStatus.BAD_REQUEST
            );
        }
        String locale = CatalogValidationSupport.normalizeLocale(rawLocale);
        boolean arabic = "ar".equals(locale);

        DeliveryZone zoneEntity = deliveryZoneRepository.findActiveByIdWithGovernorate(zoneId)
                .orElseThrow(() -> new AppException(
                        "DELIVERY_ZONE_NOT_FOUND",
                        "Selected delivery zone was not found.",
                        HttpStatus.NOT_FOUND
                ));
        DeliveryZoneDto zone = toZoneDto(zoneEntity, arabic);

        ResolvedProductVariant resolved = resolveProductAndVariant(rawProductSlug, rawSku);
        ProductVariant variant = resolved.variant();
        boolean heavy = resolved.heavyAppliance();
        boolean inStock = variant.getStockQuantity() > 0;

        BigDecimal unitPrice = variant.getPrice() != null ? variant.getPrice() : BigDecimal.ZERO;
        BigDecimal itemSubtotal = unitPrice.multiply(BigDecimal.valueOf(quantity))
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal baseFee = scaleMoney(zone.baseShippingFee());
        BigDecimal heavySurcharge = heavy ? scaleMoney(zone.heavyApplianceSurcharge()) : ZERO_MONEY;
        BigDecimal threshold = zone.freeShippingThreshold() != null ? scaleMoney(zone.freeShippingThreshold()) : null;

        boolean deliveryAvailable = true;
        String unavailableReason = null;
        if (!zone.homeDeliverySupported()) {
            deliveryAvailable = false;
            unavailableReason = arabic
                    ? "التوصيل المنزلي غير متاح لهذه المنطقة حالياً — يمكنك الاستلام من أقرب فرع لزينترو."
                    : "Home delivery is not available to this area yet — Store Pickup is available at Zyntro branches.";
        } else if (heavy && !zone.heavyDeliverySupported()) {
            deliveryAvailable = false;
            unavailableReason = arabic
                    ? "شحن الأجهزة الكبيرة غير متاح لهذه المنطقة البعيدة — يمكنك الاستلام من فرع زينترو."
                    : "Heavy appliance delivery is not available to this remote area — Store Pickup is available at Zyntro branches.";
        }

        BigDecimal shippingFee = null;
        boolean freeShipping = false;
        BigDecimal amountForFreeShipping = null;
        LocalDate earliestDate = null;
        LocalDate latestDate = null;
        String estimatedWindowText = null;
        boolean ordersBeforeCutoff = false;
        String handlingNote = null;

        if (deliveryAvailable) {
            if (heavy) {
                shippingFee = baseFee.add(heavySurcharge).setScale(2, RoundingMode.HALF_UP);
                handlingNote = arabic
                        ? "يشمل توصيل مجدول بفريق مخصص للأجهزة الكبيرة حتى باب الشقة وفحصاً ظاهرياً عند التسليم."
                        : "Includes scheduled two-person heavy-appliance delivery and exterior inspection at handoff.";
            } else if (threshold != null && itemSubtotal.compareTo(threshold) >= 0) {
                shippingFee = ZERO_MONEY;
                freeShipping = true;
                amountForFreeShipping = ZERO_MONEY;
            } else {
                shippingFee = baseFee;
                if (threshold != null) {
                    amountForFreeShipping = threshold.subtract(itemSubtotal).setScale(2, RoundingMode.HALF_UP);
                }
            }

            int extraDays = heavy ? Math.max(0, zone.heavyExtraDays()) : 0;
            EtaWindow eta = DeliveryCalendarSupport.computeEtaWindow(
                    deliveryClock,
                    zone.minEtaDays() + extraDays,
                    zone.maxEtaDays() + extraDays,
                    arabic
            );
            earliestDate = eta.earliestDate();
            latestDate = eta.latestDate();
            estimatedWindowText = eta.formattedWindow();
            ordersBeforeCutoff = eta.ordersBeforeCutoff();
        }

        return new DeliveryEstimateDto(
                zone,
                resolved.product().getSlug(),
                variant.getSku(),
                quantity,
                itemSubtotal,
                inStock,
                heavy,
                deliveryAvailable,
                unavailableReason,
                shippingFee,
                baseFee,
                heavySurcharge,
                freeShipping,
                heavy ? null : threshold,
                amountForFreeShipping,
                deliveryAvailable && zone.codSupported(),
                earliestDate,
                latestDate,
                estimatedWindowText,
                DeliveryCalendarSupport.CUTOFF_DISPLAY,
                ordersBeforeCutoff,
                handlingNote,
                buildReturnPolicy(heavy, arabic)
        );
    }

    @Transactional(readOnly = true)
    public PickupStoresResponseDto listPickupStores(
            String rawProductSlug,
            String rawSku,
            String rawGovernorateCode,
            Double lat,
            Double lng,
            String rawLocale
    ) {
        if ((lat == null) != (lng == null)) {
            throw new AppException(
                    "INVALID_COORDINATES",
                    "Both latitude and longitude must be provided together.",
                    HttpStatus.BAD_REQUEST
            );
        }
        if (lat != null) {
            DeliveryGeoSupport.validateEarthCoordinates(lat, lng);
        }
        String locale = CatalogValidationSupport.normalizeLocale(rawLocale);
        boolean arabic = "ar".equals(locale);
        String govFilter = normalizeOptionalCode(rawGovernorateCode, MAX_GOV_CODE_LENGTH, "INVALID_GOVERNORATE_CODE");

        ResolvedProductVariant resolved = resolveProductAndVariant(rawProductSlug, rawSku);
        ProductVariant variant = resolved.variant();
        boolean heavy = resolved.heavyAppliance();

        List<CachedBranch> branches = deliveryCacheService.getOrLoad(
                "branches:" + locale,
                BRANCHES_TYPE,
                () -> loadBranchesFromDb(arabic)
        );

        List<PickupStoreDto> stores = new ArrayList<>(branches.size());
        int readyCount = 0;

        for (CachedBranch branch : branches) {
            PickupStatus status = computeDeterministicPickupStatus(branch, variant, heavy);
            if (status == PickupStatus.READY_IN_2_HOURS) {
                readyCount++;
            }
            Double distanceKm = lat != null
                    ? DeliveryGeoSupport.distanceKm(lat, lng, branch.latitude().doubleValue(), branch.longitude().doubleValue())
                    : null;

            stores.add(new PickupStoreDto(
                    branch.id(),
                    branch.code(),
                    branch.name(),
                    branch.governorateCode(),
                    branch.governorateName(),
                    branch.zoneId(),
                    branch.address(),
                    branch.phone(),
                    branch.workingHours(),
                    branch.latitude(),
                    branch.longitude(),
                    distanceKm,
                    status,
                    pickupStatusLabel(status, arabic),
                    ZERO_MONEY,
                    branch.heavyPickupEnabled()
            ));
        }

        Map<String, Integer> sortOrderByCode = branches.stream()
                .collect(Collectors.toMap(CachedBranch::code, CachedBranch::sortOrder, (a, b) -> a));

        stores.sort(Comparator
                .comparing((PickupStoreDto s) -> govFilter != null && !govFilter.equals(s.governorateCode()))
                .thenComparingInt(s -> statusPriority(s.pickupStatus()))
                .thenComparing(PickupStoreDto::distanceKm, Comparator.nullsLast(Double::compareTo))
                .thenComparingInt(s -> sortOrderByCode.getOrDefault(s.code(), Integer.MAX_VALUE))
                .thenComparing(PickupStoreDto::name));

        return new PickupStoresResponseDto(
                resolved.product().getSlug(),
                variant.getSku(),
                heavy,
                readyCount,
                stores.size(),
                stores
        );
    }

    private DeliveryZonesResponseDto loadZonesTreeFromDb(boolean arabic) {
        List<DeliveryZone> rows = deliveryZoneRepository.findAllActiveWithGovernorate();
        Map<UUID, List<DeliveryZoneDto>> zonesByGov = new LinkedHashMap<>();
        Map<UUID, Governorate> govById = new LinkedHashMap<>();
        UUID defaultZoneId = null;
        String defaultGovCode = null;

        for (DeliveryZone entity : rows) {
            Governorate gov = entity.getGovernorate();
            govById.putIfAbsent(gov.getId(), gov);
            zonesByGov.computeIfAbsent(gov.getId(), ignored -> new ArrayList<>())
                    .add(toZoneDto(entity, arabic));

            if (DEFAULT_ZONE_CODE.equals(entity.getCode())) {
                defaultZoneId = entity.getId();
                defaultGovCode = gov.getCode();
            }
        }

        if (defaultZoneId == null && !rows.isEmpty()) {
            DeliveryZone first = rows.get(0);
            defaultZoneId = first.getId();
            defaultGovCode = first.getGovernorate().getCode();
        }

        List<GovernorateWithZonesDto> governorates = new ArrayList<>(govById.size());
        for (Map.Entry<UUID, Governorate> entry : govById.entrySet()) {
            Governorate g = entry.getValue();
            governorates.add(new GovernorateWithZonesDto(
                    g.getId(),
                    g.getCode(),
                    arabic ? CatalogValidationSupport.fallbackText(g.getNameAr(), g.getNameEn()) : g.getNameEn(),
                    g.getRegion(),
                    zonesByGov.getOrDefault(entry.getKey(), List.of())
            ));
        }
        return new DeliveryZonesResponseDto(defaultZoneId, defaultGovCode, governorates);
    }

    private List<CachedBranch> loadBranchesFromDb(boolean arabic) {
        return storeBranchRepository.findAllActivePickupWithGovernorate().stream()
                .map(b -> new CachedBranch(
                        b.getId(),
                        b.getCode(),
                        b.getGovernorate().getCode(),
                        arabic ? CatalogValidationSupport.fallbackText(b.getGovernorate().getNameAr(), b.getGovernorate().getNameEn()) : b.getGovernorate().getNameEn(),
                        b.getGovernorate().getRegion(),
                        b.getZone() != null ? b.getZone().getId() : null,
                        arabic ? CatalogValidationSupport.fallbackText(b.getAddressAr(), b.getAddressEn()) : b.getAddressEn(),
                        arabic ? CatalogValidationSupport.fallbackText(b.getNameAr(), b.getNameEn()) : b.getNameEn(),
                        b.getPhone(),
                        arabic ? CatalogValidationSupport.fallbackText(b.getWorkingHoursAr(), b.getWorkingHoursEn()) : b.getWorkingHoursEn(),
                        b.getLatitude(),
                        b.getLongitude(),
                        b.isHeavyPickupEnabled(),
                        b.getSortOrder()
                ))
                .toList();
    }

    private ResolvedProductVariant resolveProductAndVariant(String rawProductSlug, String rawSku) {
        String slug = rawProductSlug == null ? "" : rawProductSlug.trim().toLowerCase(Locale.ROOT);
        if (slug.isEmpty() || slug.length() > MAX_SLUG_LENGTH || !SLUG_PATTERN.matcher(slug).matches()) {
            throw new AppException("INVALID_PRODUCT_SLUG", "Valid productSlug is required.", HttpStatus.BAD_REQUEST);
        }
        String sku = rawSku == null ? null : rawSku.trim();
        if (sku != null && sku.length() > MAX_SKU_LENGTH) {
            throw new AppException("INVALID_SKU", "SKU parameter exceeds maximum length.", HttpStatus.BAD_REQUEST);
        }
        if (sku != null && sku.isEmpty()) {
            sku = null;
        }

        Optional<ProductDocument> found = productRepository.findBySlug(slug);
        if (found.isEmpty()) {
            found = productRepository.findByPreviousSlugsContaining(slug);
        }
        ProductDocument product = found
                .filter(p -> p.getStatus() == ProductStatus.PUBLISHED)
                .orElseThrow(() -> new AppException("PRODUCT_NOT_FOUND", "Product not found.", HttpStatus.NOT_FOUND));

        if (product.getCategoryId() == null || product.getCategoryId().isBlank()) {
            throw new AppException("PRODUCT_NOT_FOUND", "Product not found.", HttpStatus.NOT_FOUND);
        }
        CategoryDocument leafCategory = categoryRepository.findById(product.getCategoryId()).orElse(null);
        if (leafCategory == null) {
            throw new AppException("PRODUCT_NOT_FOUND", "Product not found.", HttpStatus.NOT_FOUND);
        }
        Map<String, CategoryDocument> categoryMap = new LinkedHashMap<>();
        categoryMap.put(leafCategory.getId(), leafCategory);
        if (leafCategory.getAncestors() != null && !leafCategory.getAncestors().isEmpty()) {
            categoryRepository.findAllById(leafCategory.getAncestors())
                    .forEach(c -> categoryMap.put(c.getId(), c));
        }
        if (!ProductProjectionSupport.isCategoryHierarchyActive(leafCategory, categoryMap)) {
            throw new AppException("PRODUCT_NOT_FOUND", "Product not found.", HttpStatus.NOT_FOUND);
        }

        if (product.getBrandId() == null || product.getBrandId().isBlank()) {
            throw new AppException("PRODUCT_NOT_FOUND", "Product not found.", HttpStatus.NOT_FOUND);
        }
        BrandDocument brand = brandRepository.findById(product.getBrandId()).orElse(null);
        if (brand == null || !brand.isActive()) {
            throw new AppException("PRODUCT_NOT_FOUND", "Product not found.", HttpStatus.NOT_FOUND);
        }

        List<ProductVariant> activeVariants = ProductProjectionSupport.activeVariantsOf(product);
        if (activeVariants.isEmpty()) {
            throw new AppException("VARIANT_NOT_FOUND", "No active variants available for this product.", HttpStatus.NOT_FOUND);
        }

        ProductVariant selected;
        if (sku != null) {
            String targetSku = sku;
            selected = activeVariants.stream()
                    .filter(v -> v.getSku() != null && v.getSku().equalsIgnoreCase(targetSku))
                    .findFirst()
                    .orElseThrow(() -> new AppException("VARIANT_NOT_FOUND", "Product variant SKU not found.", HttpStatus.NOT_FOUND));
        } else {
            selected = activeVariants.stream()
                    .filter(v -> v.isDefaultVariant() && v.getStockQuantity() > 0)
                    .findFirst()
                    .or(() -> activeVariants.stream().filter(v -> v.getStockQuantity() > 0).findFirst())
                    .or(() -> activeVariants.stream().filter(ProductVariant::isDefaultVariant).findFirst())
                    .orElse(activeVariants.get(0));
        }

        boolean heavy = isHeavyAppliance(product, leafCategory, categoryMap);
        return new ResolvedProductVariant(product, selected, heavy);
    }

    private boolean evaluateHeavyAppliance(
            ProductDocument product,
            CategoryDocument leafCategory,
            Map<String, CategoryDocument> categoryMap
    ) {
        if (leafCategory == null) {
            return false;
        }
        boolean isTv = false;
        if (matchesSlug(leafCategory, HEAVY_CATEGORY_SLUGS)) {
            return true;
        }
        if ("tvs".equals(normalizeSlug(leafCategory.getSlug()))) {
            isTv = true;
        }
        if (leafCategory.getAncestors() != null) {
            for (String ancId : leafCategory.getAncestors()) {
                CategoryDocument anc = categoryMap.get(ancId);
                if (anc == null) {
                    continue;
                }
                if (matchesSlug(anc, HEAVY_CATEGORY_SLUGS)) {
                    return true;
                }
                if ("tvs".equals(normalizeSlug(anc.getSlug()))) {
                    isTv = true;
                }
            }
        }
        if (isTv && product.getSpecs() != null) {
            BigDecimal screenSize = parseNumericSpec(product.getSpecs().get("screen_size_inch"));
            return screenSize != null && screenSize.compareTo(LARGE_TV_THRESHOLD_INCH) >= 0;
        }
        return false;
    }

    private static PickupStatus computeDeterministicPickupStatus(
            CachedBranch branch,
            ProductVariant variant,
            boolean heavyAppliance
    ) {
        if (!variant.isActive() || variant.getStockQuantity() <= 0) {
            return PickupStatus.OUT_OF_STOCK;
        }
        if (heavyAppliance && !branch.heavyPickupEnabled()) {
            return PickupStatus.OUT_OF_STOCK;
        }
        CRC32 crc = new CRC32();
        String key = branch.code() + ":" + Objects.toString(variant.getSku(), "");
        crc.update(key.getBytes(StandardCharsets.UTF_8));
        long bucket = Math.floorMod(crc.getValue(), 10);

        boolean flagship = FLAGSHIP_REGIONS.contains(branch.region());
        if (flagship) {
            if (variant.getStockQuantity() >= 5 && bucket < 7) {
                return PickupStatus.READY_IN_2_HOURS;
            }
            if (bucket < 9) {
                return PickupStatus.AVAILABLE_IN_2_DAYS;
            }
            return PickupStatus.OUT_OF_STOCK;
        }
        if (variant.getStockQuantity() >= 8 && bucket < 4) {
            return PickupStatus.READY_IN_2_HOURS;
        }
        if (bucket < 8) {
            return PickupStatus.AVAILABLE_IN_2_DAYS;
        }
        return PickupStatus.OUT_OF_STOCK;
    }

    private static int statusPriority(PickupStatus status) {
        return switch (status) {
            case READY_IN_2_HOURS -> 0;
            case AVAILABLE_IN_2_DAYS -> 1;
            case OUT_OF_STOCK -> 2;
        };
    }

    private static String pickupStatusLabel(PickupStatus status, boolean arabic) {
        return switch (status) {
            case READY_IN_2_HOURS -> arabic ? "جاهز للاستلام خلال ساعتين" : "Ready in 2 hours";
            case AVAILABLE_IN_2_DAYS -> arabic ? "متاح في الفرع خلال يومين" : "Available in 2 days";
            case OUT_OF_STOCK -> arabic ? "غير متوفر حالياً بهذا الفرع" : "Out of stock at this branch";
        };
    }

    private static ReturnPolicyDto buildReturnPolicy(boolean heavyAppliance, boolean arabic) {
        if (arabic) {
            return new ReturnPolicyDto(
                    14,
                    30,
                    "إرجاع سهل خلال 14 يوماً واستبدال الأجهزة المعيبة خلال 30 يوماً",
                    "يمكنك إرجاع المنتجات غير المفتوحة وفي حالتها الأصلية خلال 14 يوماً من تاريخ الاستلام، أو استبدال المنتجات ذات عيوب الصناعة خلال 30 يوماً بتقرير فني معتمد.",
                    heavyAppliance
                            ? "بالنسبة للأجهزة الكبيرة والشاشات 65 بوصة فأكثر: يُرجى فحص العبوة والتأكد من سلامتها مع مندوب التوصيل قبل التركيب أو التوقيع النهائي."
                            : null,
                    List.of(
                            new ReturnFaqDto(
                                    "متى يمكنني إرجاع المنتج؟",
                                    "خلال 14 يوماً من الاستلام بشرط أن يكون المنتج في عبوته الأصلية المغلقة مع كافة الملحقات والفاتورة."
                            ),
                            new ReturnFaqDto(
                                    "ماذا إذا وصل المنتج به عيب صناعة؟",
                                    "يشمل الاستبدال خلال 30 يوماً بعد فحص سريع من مركز الخدمة المعتمد دون أي رسوم شحن إضافية."
                            ),
                            new ReturnFaqDto(
                                    "كيف تتم معاينة الأجهزة المنزلية الكبيرة والشاشات؟",
                                    "يتولى فريق التوصيل المخصص فحص الجهاز خارجياً عند التسليم. لا تقم بفتح أو تركيب الأجهزة التي تشترط تركيب الوكيل للحفاظ على الضمان."
                            ),
                            new ReturnFaqDto(
                                    "كم يستغرق استرداد المبلغ؟",
                                    "يُرد المبلغ إلى البطاقة البنكية خلال 3–7 أيام عمل بعد اعتماد الفحص، أو فوراً كرصيد لدى زينترو عند الطلب."
                            )
                    )
            );
        }
        return new ReturnPolicyDto(
                14,
                30,
                "14-day easy returns & 30-day defective exchange",
                "Return unopened items in original factory packaging within 14 days of delivery, or exchange verified defective electronics within 30 days.",
                heavyAppliance
                        ? "Heavy appliances & 65\"+ TVs: please inspect the exterior with our two-person delivery crew at handoff before final sign-off or installation."
                        : null,
                List.of(
                        new ReturnFaqDto(
                                "When can I return a sealed item?",
                                "Within 14 days of delivery as long as the product remains sealed in original packaging with all accessories and invoice."
                        ),
                        new ReturnFaqDto(
                                "What if my device arrives defective?",
                                "Verified manufacturer defects qualify for free pickup and replacement within 30 days through an authorized service report."
                        ),
                        new ReturnFaqDto(
                                "How are large TVs and appliances inspected?",
                                "Our scheduled two-person crew assists with exterior inspection at delivery. Do not break brand-installation seals on appliances that require agent setup."
                        ),
                        new ReturnFaqDto(
                                "How long do refunds take?",
                                "Card refunds complete within 3–7 business days after inspection approval."
                        )
                )
        );
    }

    private static DeliveryZoneDto toZoneDto(DeliveryZone entity, boolean arabic) {
        Governorate gov = entity.getGovernorate();
        return new DeliveryZoneDto(
                entity.getId(),
                gov.getId(),
                gov.getCode(),
                arabic ? CatalogValidationSupport.fallbackText(gov.getNameAr(), gov.getNameEn()) : gov.getNameEn(),
                entity.getCode(),
                arabic ? CatalogValidationSupport.fallbackText(entity.getNameAr(), entity.getNameEn()) : entity.getNameEn(),
                scaleMoney(entity.getBaseShippingFee()),
                scaleMoney(entity.getHeavyApplianceSurcharge()),
                entity.getFreeShippingThreshold() != null ? scaleMoney(entity.getFreeShippingThreshold()) : null,
                entity.getMinEtaDays(),
                entity.getMaxEtaDays(),
                entity.getHeavyExtraDays(),
                entity.isCodSupported(),
                entity.isHomeDeliverySupported(),
                entity.isHeavyDeliverySupported(),
                entity.getCenterLat(),
                entity.getCenterLng()
        );
    }

    private static BigDecimal scaleMoney(BigDecimal value) {
        return (value == null ? BigDecimal.ZERO : value).setScale(2, RoundingMode.HALF_UP);
    }

    private static boolean matchesSlug(CategoryDocument cat, Set<String> targets) {
        return targets.contains(normalizeSlug(cat.getSlug()));
    }

    private static String normalizeSlug(String slug) {
        return slug == null ? "" : slug.trim().toLowerCase(Locale.ROOT);
    }

    private static String normalizeOptionalCode(String raw, int maxLen, String errorCode) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim().toLowerCase(Locale.ROOT);
        if (trimmed.length() > maxLen) {
            throw new AppException(errorCode, "Filter parameter exceeds maximum length.", HttpStatus.BAD_REQUEST);
        }
        return trimmed;
    }

    private static BigDecimal parseNumericSpec(Object raw) {
        if (raw instanceof BigDecimal bd) {
            return bd;
        }
        if (raw instanceof Number n) {
            double d = n.doubleValue();
            return Double.isFinite(d) ? BigDecimal.valueOf(d) : null;
        }
        if (raw instanceof String s) {
            try {
                BigDecimal parsed = new BigDecimal(s.trim());
                return parsed;
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }
}
