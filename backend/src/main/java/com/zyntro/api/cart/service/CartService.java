package com.zyntro.api.cart.service;

import com.zyntro.api.cart.config.CartProperties;
import com.zyntro.api.cart.dto.CartDtos.CartDto;
import com.zyntro.api.cart.dto.CartDtos.CartItemDto;
import com.zyntro.api.cart.dto.CartDtos.CartWarningDto;
import com.zyntro.api.cart.store.CartStore;
import com.zyntro.api.cart.store.CartStore.StoredCart;
import com.zyntro.api.cart.store.CartStore.StoredCartItem;
import com.zyntro.api.catalog.domain.BrandDocument;
import com.zyntro.api.catalog.domain.CategoryDocument;
import com.zyntro.api.catalog.dto.CatalogValidationSupport;
import com.zyntro.api.catalog.repository.BrandRepository;
import com.zyntro.api.catalog.repository.CategoryRepository;
import com.zyntro.api.common.exception.AppException;
import com.zyntro.api.coupon.dto.CouponDtos.CouponEvaluation;
import com.zyntro.api.coupon.dto.CouponDtos.CouponItemInput;
import com.zyntro.api.coupon.dto.CouponDtos.SetSlugAncestors;
import com.zyntro.api.coupon.service.CouponService;
import com.zyntro.api.delivery.domain.FulfillmentType;
import com.zyntro.api.delivery.service.DeliveryEstimatorService;
import com.zyntro.api.delivery.service.DeliveryEstimatorService.CartDeliveryEstimate;
import com.zyntro.api.delivery.service.DeliveryEstimatorService.CartShippingItem;
import com.zyntro.api.inventory.domain.SkuInventory;
import com.zyntro.api.inventory.repository.SkuInventoryRepository;
import com.zyntro.api.inventory.sync.InventorySyncService;
import com.zyntro.api.media.service.MediaStorageService;
import com.zyntro.api.payment.domain.ProductSellerOffer;
import com.zyntro.api.payment.repository.ProductSellerOfferRepository;
import com.zyntro.api.product.domain.ProductDocument;
import com.zyntro.api.product.domain.ProductMediaItem;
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
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class CartService {

    private static final BigDecimal ZERO_MONEY = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    private final CartStore cartStore;
    private final CartProperties cartProperties;
    private final SkuInventoryRepository skuInventoryRepository;
    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final BrandRepository brandRepository;
    private final MediaStorageService mediaStorageService;
    private final DeliveryEstimatorService deliveryEstimatorService;
    private final CouponService couponService;
    private final ProductSellerOfferRepository sellerOfferRepository;

    public record HydratedCartLine(
            CartItemDto dto,
            ProductDocument product,
            ProductVariant variant,
            CategoryDocument category,
            Set<String> categoryAncestorSlugs,
            BrandDocument brand,
            boolean heavyAppliance,
            String sellerCode,
            String sellerNameEn,
            String sellerNameAr,
            boolean fulfilledByZyntro
    ) {
        public HydratedCartLine(
                CartItemDto dto,
                ProductDocument product,
                ProductVariant variant,
                CategoryDocument category,
                Set<String> categoryAncestorSlugs,
                BrandDocument brand,
                boolean heavyAppliance
        ) {
            this(dto, product, variant, category, categoryAncestorSlugs, brand, heavyAppliance,
                    null, null, null, true);
        }
    }

    public record HydratedCart(
            CartDto cartDto,
            List<HydratedCartLine> lines,
            CouponEvaluation couponEvaluation,
            CartDeliveryEstimate deliveryEstimate
    ) {
    }

    @Transactional(readOnly = true)
    public CartDto getCart(
            UUID userId,
            String guestToken,
            String rawLocale,
            UUID zoneId,
            UUID pickupBranchId,
            FulfillmentType fulfillmentType
    ) {
        StoredCart stored = loadCart(userId, guestToken);
        return hydrate(stored, userId, rawLocale, zoneId, pickupBranchId, fulfillmentType).cartDto();
    }

    @Transactional(readOnly = true)
    public HydratedCart hydrateForCheckout(
            UUID userId,
            String rawLocale,
            UUID zoneId,
            UUID pickupBranchId,
            FulfillmentType fulfillmentType,
            String couponOverride
    ) {
        StoredCart stored = cartStore.loadUserCart(userId.toString());
        if (couponOverride != null && !couponOverride.isBlank()) {
            stored = new StoredCart(stored.items(), CouponService.normalizeCode(couponOverride));
        }
        return hydrate(stored, userId, rawLocale, zoneId, pickupBranchId, fulfillmentType);
    }

    @Transactional(readOnly = true)
    public CartDto addItem(UUID userId, String guestToken, String rawSku, int quantity, String rawLocale) {
        return addItem(userId, guestToken, rawSku, quantity, rawLocale, null);
    }

    @Transactional(readOnly = true)
    public CartDto addItem(UUID userId, String guestToken, String rawSku, int quantity, String rawLocale, UUID zoneId) {
        String sku = InventorySyncService.normalizeSku(rawSku);
        validateQuantity(quantity);

        SkuInventory inventory = requireActiveInventory(sku);
        StoredCart cart = loadCart(userId, guestToken);
        List<StoredCartItem> items = new ArrayList<>(cart.items());

        int idx = findItemIndex(items, sku);
        if (idx >= 0) {
            StoredCartItem existing = items.get(idx);
            int targetQty = existing.quantity() + quantity;
            if (targetQty > cartProperties.maxQtyPerSku()) {
                throw new AppException(
                        "MAX_QTY_EXCEEDED",
                        "Maximum quantity per item is " + cartProperties.maxQtyPerSku() + ".",
                        HttpStatus.BAD_REQUEST
                );
            }
            if (targetQty > inventory.getAvailableQty()) {
                throw new AppException(
                        "INSUFFICIENT_STOCK",
                        "Only " + inventory.getAvailableQty() + " unit(s) available in stock.",
                        HttpStatus.CONFLICT
                );
            }
            items.set(idx, new StoredCartItem(sku, targetQty, existing.addedAt()));
        } else {
            if (items.size() >= cartProperties.maxItems()) {
                throw new AppException(
                        "CART_FULL",
                        "Cart cannot contain more than " + cartProperties.maxItems() + " distinct items.",
                        HttpStatus.BAD_REQUEST
                );
            }
            if (quantity > inventory.getAvailableQty()) {
                throw new AppException(
                        "INSUFFICIENT_STOCK",
                        "Only " + inventory.getAvailableQty() + " unit(s) available in stock.",
                        HttpStatus.CONFLICT
                );
            }
            items.add(new StoredCartItem(sku, quantity, Instant.now()));
        }

        StoredCart updated = new StoredCart(items, cart.couponCode());
        saveCart(userId, guestToken, updated);
        return hydrate(updated, userId, rawLocale, zoneId, null, FulfillmentType.HOME_DELIVERY).cartDto();
    }

    @Transactional(readOnly = true)
    public CartDto updateItemQuantity(UUID userId, String guestToken, String rawSku, int quantity, String rawLocale) {
        return updateItemQuantity(userId, guestToken, rawSku, quantity, rawLocale, null);
    }

    @Transactional(readOnly = true)
    public CartDto updateItemQuantity(UUID userId, String guestToken, String rawSku, int quantity, String rawLocale, UUID zoneId) {
        String sku = InventorySyncService.normalizeSku(rawSku);
        validateQuantity(quantity);

        StoredCart cart = loadCart(userId, guestToken);
        List<StoredCartItem> items = new ArrayList<>(cart.items());
        int idx = findItemIndex(items, sku);
        if (idx < 0) {
            throw new AppException("CART_ITEM_NOT_FOUND", "Item is not in your cart.", HttpStatus.NOT_FOUND);
        }
        SkuInventory inventory = requireActiveInventory(sku);
        if (quantity > inventory.getAvailableQty()) {
            throw new AppException(
                    "INSUFFICIENT_STOCK",
                    "Only " + inventory.getAvailableQty() + " unit(s) available in stock.",
                    HttpStatus.CONFLICT
            );
        }
        items.set(idx, new StoredCartItem(sku, quantity, items.get(idx).addedAt()));
        StoredCart updated = new StoredCart(items, cart.couponCode());
        saveCart(userId, guestToken, updated);
        return hydrate(updated, userId, rawLocale, zoneId, null, FulfillmentType.HOME_DELIVERY).cartDto();
    }

    @Transactional(readOnly = true)
    public CartDto removeItem(UUID userId, String guestToken, String rawSku, String rawLocale) {
        return removeItem(userId, guestToken, rawSku, rawLocale, null);
    }

    @Transactional(readOnly = true)
    public CartDto removeItem(UUID userId, String guestToken, String rawSku, String rawLocale, UUID zoneId) {
        String sku = InventorySyncService.normalizeSku(rawSku);
        StoredCart cart = loadCart(userId, guestToken);
        List<StoredCartItem> items = cart.items().stream()
                .filter(i -> !InventorySyncService.normalizeSku(i.sku()).equals(sku))
                .toList();
        StoredCart updated = new StoredCart(items, items.isEmpty() ? null : cart.couponCode());
        saveCart(userId, guestToken, updated);
        return hydrate(updated, userId, rawLocale, zoneId, null, FulfillmentType.HOME_DELIVERY).cartDto();
    }

    public CartDto clearCart(UUID userId, String guestToken, String rawLocale) {
        if (userId != null) {
            cartStore.deleteUserCart(userId.toString());
        } else if (guestToken != null) {
            cartStore.deleteGuestCart(guestToken);
        }
        return emptyCartDto();
    }

    @Transactional(readOnly = true)
    public CartDto applyCoupon(UUID userId, String guestToken, String rawCode, String rawLocale) {
        return applyCoupon(userId, guestToken, rawCode, rawLocale, null);
    }

    @Transactional(readOnly = true)
    public CartDto applyCoupon(UUID userId, String guestToken, String rawCode, String rawLocale, UUID zoneId) {
        String locale = CatalogValidationSupport.normalizeLocale(rawLocale);
        boolean arabic = "ar".equals(locale);
        String normalizedCode = CouponService.normalizeCode(rawCode);
        if (normalizedCode == null) {
            throw new AppException("INVALID_COUPON", arabic ? "كود الخصم غير صالح." : "Invalid promo code.", HttpStatus.BAD_REQUEST);
        }
        StoredCart cart = loadCart(userId, guestToken);
        if (cart.items().isEmpty()) {
            throw new AppException("CART_EMPTY", arabic ? "أضف منتجات أولاً قبل تطبيق كود الخصم." : "Add items to your cart before applying a promo code.", HttpStatus.BAD_REQUEST);
        }
        StoredCart candidate = new StoredCart(cart.items(), normalizedCode);
        HydratedCart hydrated = hydrate(candidate, userId, rawLocale, zoneId, null, FulfillmentType.HOME_DELIVERY);
        if (hydrated.couponEvaluation() == null || !hydrated.couponEvaluation().valid()) {
            String errCode = hydrated.couponEvaluation() != null ? hydrated.couponEvaluation().errorCode() : "INVALID_COUPON";
            String msg = hydrated.couponEvaluation() != null ? hydrated.couponEvaluation().message() : "Invalid promo code.";
            throw new AppException(errCode, msg, HttpStatus.BAD_REQUEST);
        }
        saveCart(userId, guestToken, candidate);
        return hydrated.cartDto();
    }

    @Transactional(readOnly = true)
    public CartDto removeCoupon(UUID userId, String guestToken, String rawLocale) {
        return removeCoupon(userId, guestToken, rawLocale, null);
    }

    @Transactional(readOnly = true)
    public CartDto removeCoupon(UUID userId, String guestToken, String rawLocale, UUID zoneId) {
        StoredCart cart = loadCart(userId, guestToken);
        StoredCart updated = new StoredCart(cart.items(), null);
        saveCart(userId, guestToken, updated);
        return hydrate(updated, userId, rawLocale, zoneId, null, FulfillmentType.HOME_DELIVERY).cartDto();
    }

    @Transactional(readOnly = true)
    public CartDto mergeGuestCartIntoUser(String guestToken, UUID userId, String rawLocale) {
        if (guestToken == null || guestToken.isBlank() || userId == null) {
            return userId != null
                    ? getCart(userId, null, rawLocale, null, null, FulfillmentType.HOME_DELIVERY)
                    : emptyCartDto();
        }
        StoredCart guestCart = cartStore.loadGuestCart(guestToken);
        StoredCart userCart = cartStore.loadUserCart(userId.toString());
        if (guestCart.items().isEmpty() && (guestCart.couponCode() == null || guestCart.couponCode().isBlank())) {
            cartStore.deleteGuestCart(guestToken);
            return hydrate(userCart, userId, rawLocale, null, null, FulfillmentType.HOME_DELIVERY).cartDto();
        }

        Map<String, StoredCartItem> merged = new LinkedHashMap<>();
        for (StoredCartItem item : userCart.items()) {
            merged.put(InventorySyncService.normalizeSku(item.sku()), item);
        }
        Set<String> candidateSkus = new HashSet<>(merged.keySet());
        for (StoredCartItem item : guestCart.items()) {
            candidateSkus.add(InventorySyncService.normalizeSku(item.sku()));
        }
        Map<String, SkuInventory> inventoryBySku = loadInventoryMap(candidateSkus);

        for (StoredCartItem guestItem : guestCart.items()) {
            String sku = InventorySyncService.normalizeSku(guestItem.sku());
            SkuInventory inv = inventoryBySku.get(sku);
            if (inv == null || !inv.isActive() || inv.getAvailableQty() <= 0) {
                continue;
            }
            if (!merged.containsKey(sku) && merged.size() >= cartProperties.maxItems()) {
                break;
            }
            int existingQty = merged.containsKey(sku) ? merged.get(sku).quantity() : 0;
            int cap = Math.min(cartProperties.maxQtyPerSku(), inv.getAvailableQty());
            int clamped = Math.min(cap, existingQty + Math.max(1, guestItem.quantity()));
            if (clamped > 0) {
                merged.put(sku, new StoredCartItem(sku, clamped, Instant.now()));
            }
        }

        String coupon = userCart.couponCode() != null ? userCart.couponCode() : guestCart.couponCode();
        StoredCart result = new StoredCart(new ArrayList<>(merged.values()), coupon);
        cartStore.saveUserCart(userId.toString(), result);
        cartStore.deleteGuestCart(guestToken);
        return hydrate(result, userId, rawLocale, null, null, FulfillmentType.HOME_DELIVERY).cartDto();
    }

    public void clearUserCartAfterCheckout(UUID userId) {
        cartStore.deleteUserCart(userId.toString());
    }

    private HydratedCart hydrate(
            StoredCart stored,
            UUID userId,
            String rawLocale,
            UUID zoneId,
            UUID pickupBranchId,
            FulfillmentType fulfillmentType
    ) {
        String locale = CatalogValidationSupport.normalizeLocale(rawLocale);
        boolean arabic = "ar".equals(locale);
        FulfillmentType effectiveFulfillment = fulfillmentType == null ? FulfillmentType.HOME_DELIVERY : fulfillmentType;

        if (stored == null || stored.items().isEmpty()) {
            return new HydratedCart(emptyCartDto(effectiveFulfillment), List.of(), null, null);
        }

        Set<String> skus = new HashSet<>();
        stored.items().forEach(i -> skus.add(InventorySyncService.normalizeSku(i.sku())));
        Map<String, SkuInventory> inventoryBySku = loadInventoryMap(skus);

        // Batch-resolve curated partner seller offers ({BASE_SKU}__SLR_{CODE}) -> baseSku
        Set<String> offerSkuCandidates = skus.stream()
                .filter(InventorySyncService::isPartnerOfferSku)
                .collect(java.util.stream.Collectors.toSet());
        Map<String, ProductSellerOffer> offerBySku = new HashMap<>();
        if (!offerSkuCandidates.isEmpty()) {
            sellerOfferRepository.findByOfferSkuIn(offerSkuCandidates)
                    .forEach(o -> offerBySku.put(InventorySyncService.normalizeSku(o.getOfferSku()), o));
        }

        Set<String> lookupBaseSkus = new HashSet<>();
        for (String sku : skus) {
            ProductSellerOffer offer = offerBySku.get(sku);
            if (offer != null && offer.isActive()) {
                lookupBaseSkus.add(InventorySyncService.normalizeSku(offer.getBaseSku()));
            } else {
                lookupBaseSkus.add(sku);
            }
        }

        List<ProductDocument> products = productRepository.findByVariantsSkuIn(lookupBaseSkus);
        Map<String, ProductDocument> productBySku = new HashMap<>();
        Set<String> categoryIds = new HashSet<>();
        Set<String> brandIds = new HashSet<>();
        for (ProductDocument p : products) {
            if (p.getCategoryId() != null) categoryIds.add(p.getCategoryId());
            if (p.getBrandId() != null) brandIds.add(p.getBrandId());
            if (p.getVariants() != null) {
                for (ProductVariant v : p.getVariants()) {
                    if (v.getSku() != null) {
                        productBySku.put(InventorySyncService.normalizeSku(v.getSku()), p);
                    }
                }
            }
        }

        Map<String, CategoryDocument> categoryMap =
                ProductProjectionSupport.loadCategoryMapWithAncestors(categoryRepository, categoryIds);
        Map<String, BrandDocument> brandMap = new HashMap<>();
        if (!brandIds.isEmpty()) {
            brandRepository.findAllById(brandIds).forEach(b -> brandMap.put(b.getId(), b));
        }

        List<CartItemDto> itemDtos = new ArrayList<>();
        List<HydratedCartLine> lines = new ArrayList<>();
        List<CartWarningDto> warnings = new ArrayList<>();
        List<CouponItemInput> couponInputs = new ArrayList<>();
        List<CartShippingItem> shippingItems = new ArrayList<>();

        BigDecimal subtotal = ZERO_MONEY;
        int totalQty = 0;

        for (StoredCartItem storedItem : stored.items()) {
            String sku = InventorySyncService.normalizeSku(storedItem.sku());
            ProductSellerOffer offer = offerBySku.get(sku);
            boolean isPartnerOffer = InventorySyncService.isPartnerOfferSku(sku);
            if (isPartnerOffer && (offer == null || !offer.isActive())) {
                warnings.add(new CartWarningDto(
                        "ITEM_UNAVAILABLE",
                        sku,
                        arabic ? "عرض البائع لم يعد متاحاً." : "This seller offer is no longer available."
                ));
                continue;
            }
            String baseSku = offer != null ? InventorySyncService.normalizeSku(offer.getBaseSku()) : sku;
            SkuInventory inv = inventoryBySku.get(sku);
            ProductDocument product = productBySku.get(baseSku);
            if (inv == null || product == null || product.getStatus() != ProductStatus.PUBLISHED) {
                warnings.add(new CartWarningDto(
                        "ITEM_UNAVAILABLE",
                        sku,
                        arabic ? "أحد المنتجات لم يعد متاحاً وسيتم استبعاده عند إتمام الطلب." : "One item is no longer available."
                ));
                continue;
            }
            BrandDocument brand = product.getBrandId() != null ? brandMap.get(product.getBrandId()) : null;
            CategoryDocument category = product.getCategoryId() != null ? categoryMap.get(product.getCategoryId()) : null;
            if (brand == null || !brand.isActive()
                    || !ProductProjectionSupport.isCategoryHierarchyActive(category, categoryMap)) {
                warnings.add(new CartWarningDto(
                        "ITEM_UNAVAILABLE",
                        sku,
                        arabic ? "المنتج غير متاح حالياً." : "Product is currently unavailable."
                ));
                continue;
            }
            ProductVariant variant = findVariant(product, baseSku);
            if (variant == null || !variant.isActive() || !inv.isActive()) {
                warnings.add(new CartWarningDto(
                        "ITEM_UNAVAILABLE",
                        sku,
                        arabic ? "هذا الإصدار غير متاح حالياً." : "Selected variant is no longer available."
                ));
                continue;
            }

            int availableQty = Math.max(0, inv.getAvailableQty());
            boolean inStock = availableQty > 0;
            boolean sufficient = availableQty >= storedItem.quantity();
            if (!inStock) {
                warnings.add(new CartWarningDto(
                        "OUT_OF_STOCK",
                        sku,
                        arabic ? "نفدت الكمية لهذا المنتج." : "This item is currently out of stock."
                ));
            } else if (!sufficient) {
                warnings.add(new CartWarningDto(
                        "LOW_STOCK",
                        sku,
                        arabic
                                ? "المتاح حالياً فقط " + availableQty + " قطعة."
                                : "Only " + availableQty + " unit(s) currently available."
                ));
            }

            BigDecimal unitPrice = scaleMoney(inv.getPrice());
            BigDecimal compareAt = inv.getCompareAtPrice() != null ? scaleMoney(inv.getCompareAtPrice()) : null;
            BigDecimal lineTotal = unitPrice.multiply(BigDecimal.valueOf(storedItem.quantity()))
                    .setScale(2, RoundingMode.HALF_UP);
            boolean heavy = deliveryEstimatorService.isHeavyAppliance(product, category, categoryMap);

            String title = arabic
                    ? CatalogValidationSupport.fallbackText(product.getNameAr(), product.getNameEn())
                    : product.getNameEn();
            String variantLabel = arabic
                    ? CatalogValidationSupport.fallbackText(variant.getLabelAr(), variant.getLabelEn())
                    : variant.getLabelEn();
            String brandName = arabic
                    ? CatalogValidationSupport.fallbackText(brand.getNameAr(), brand.getNameEn())
                    : brand.getNameEn();
            String imageUrl = resolveThumbnailUrl(product, variant);

            Set<String> ancestorSlugs = new HashSet<>();
            if (category.getAncestors() != null) {
                for (String ancId : category.getAncestors()) {
                    CategoryDocument anc = categoryMap.get(ancId);
                    if (anc != null && anc.getSlug() != null) {
                        ancestorSlugs.add(anc.getSlug().trim().toLowerCase(Locale.ROOT));
                    }
                }
            }

            String sellerName = null;
            boolean fulfilledByZyntro = true;
            String sellerCode = null;
            String sellerNameEn = null;
            String sellerNameAr = null;
            if (offer != null) {
                sellerCode = offer.getSellerCode();
                sellerNameEn = offer.getSellerNameEn();
                sellerNameAr = offer.getSellerNameAr();
                sellerName = arabic
                        ? CatalogValidationSupport.fallbackText(offer.getSellerNameAr(), offer.getSellerNameEn())
                        : offer.getSellerNameEn();
                fulfilledByZyntro = offer.isFulfilledByZyntro();
            }

            CartItemDto dto = new CartItemDto(
                    UUID.fromString(product.getId()),
                    product.getSlug(),
                    sku,
                    title,
                    variantLabel,
                    imageUrl,
                    brandName,
                    brand.getSlug(),
                    category.getSlug(),
                    unitPrice,
                    compareAt,
                    storedItem.quantity(),
                    availableQty,
                    lineTotal,
                    inStock,
                    inStock && sufficient,
                    heavy,
                    sellerName,
                    fulfilledByZyntro
            );
            itemDtos.add(dto);
            lines.add(new HydratedCartLine(dto, product, variant, category, ancestorSlugs, brand, heavy,
                    sellerCode, sellerNameEn, sellerNameAr, fulfilledByZyntro));
            couponInputs.add(new CouponItemInput(
                    category.getSlug(),
                    new SetSlugAncestors(ancestorSlugs),
                    brand.getSlug(),
                    lineTotal
            ));
            shippingItems.add(new CartShippingItem(heavy));
            subtotal = subtotal.add(lineTotal);
            totalQty += storedItem.quantity();
        }

        CouponEvaluation couponEval = null;
        String activeCouponCode = null;
        String activeCouponDesc = null;
        BigDecimal discountTotal = ZERO_MONEY;
        if (stored.couponCode() != null && !stored.couponCode().isBlank() && !itemDtos.isEmpty()) {
            couponEval = couponService.evaluate(stored.couponCode(), userId, couponInputs, subtotal, arabic);
            if (couponEval.valid()) {
                activeCouponCode = couponEval.code();
                activeCouponDesc = couponEval.description();
                discountTotal = scaleMoney(couponEval.discountAmount());
            } else {
                warnings.add(new CartWarningDto(couponEval.errorCode(), null, couponEval.message()));
            }
        }

        BigDecimal discountedSubtotal = subtotal.subtract(discountTotal).max(ZERO_MONEY).setScale(2, RoundingMode.HALF_UP);
        CartDeliveryEstimate delivery = null;
        BigDecimal shippingFee = ZERO_MONEY;
        boolean freeShipping = false;
        BigDecimal amountForFree = null;
        boolean hasHeavy = shippingItems.stream().anyMatch(CartShippingItem::heavyAppliance);
        boolean deliveryAvailable = true;
        String deliveryUnavailableReason = null;
        String etaText = null;

        if (!itemDtos.isEmpty() && (zoneId != null || effectiveFulfillment == FulfillmentType.STORE_PICKUP)) {
            delivery = deliveryEstimatorService.estimateCartDelivery(
                    zoneId,
                    pickupBranchId,
                    effectiveFulfillment,
                    shippingItems,
                    discountedSubtotal,
                    locale
            );
            shippingFee = delivery.shippingFee() != null ? scaleMoney(delivery.shippingFee()) : ZERO_MONEY;
            freeShipping = delivery.freeShipping();
            amountForFree = delivery.amountForFreeShipping();
            deliveryAvailable = delivery.deliveryAvailable();
            deliveryUnavailableReason = delivery.unavailableReason();
            etaText = delivery.estimatedWindowText();
        }

        BigDecimal grandTotal = discountedSubtotal.add(shippingFee).setScale(2, RoundingMode.HALF_UP);
        CartDto dto = new CartDto(
                itemDtos,
                itemDtos.size(),
                totalQty,
                subtotal,
                activeCouponCode,
                activeCouponDesc,
                discountTotal,
                effectiveFulfillment,
                shippingFee,
                freeShipping,
                amountForFree,
                grandTotal,
                hasHeavy,
                deliveryAvailable,
                deliveryUnavailableReason,
                etaText,
                warnings
        );
        return new HydratedCart(dto, lines, couponEval, delivery);
    }

    private StoredCart loadCart(UUID userId, String guestToken) {
        if (userId != null) {
            return cartStore.loadUserCart(userId.toString());
        }
        if (guestToken != null && !guestToken.isBlank()) {
            return cartStore.loadGuestCart(guestToken);
        }
        return StoredCart.empty();
    }

    private void saveCart(UUID userId, String guestToken, StoredCart cart) {
        if (userId != null) {
            cartStore.saveUserCart(userId.toString(), cart);
        } else if (guestToken != null && !guestToken.isBlank()) {
            cartStore.saveGuestCart(guestToken, cart);
        }
    }

    private SkuInventory requireActiveInventory(String sku) {
        if (sku.isEmpty() || sku.length() > 100) {
            throw new AppException("INVALID_SKU", "Invalid product SKU.", HttpStatus.BAD_REQUEST);
        }
        SkuInventory inv = skuInventoryRepository.findById(sku)
                .orElseThrow(() -> new AppException("SKU_NOT_FOUND", "Product SKU not found.", HttpStatus.NOT_FOUND));
        if (!inv.isActive()) {
            throw new AppException("SKU_UNAVAILABLE", "This product variant is not available.", HttpStatus.BAD_REQUEST);
        }
        return inv;
    }

    private void validateQuantity(int qty) {
        if (qty < 1 || qty > cartProperties.maxQtyPerSku()) {
            throw new AppException(
                    "INVALID_QUANTITY",
                    "Quantity must be between 1 and " + cartProperties.maxQtyPerSku() + ".",
                    HttpStatus.BAD_REQUEST
            );
        }
    }

    private Map<String, SkuInventory> loadInventoryMap(Set<String> skus) {
        if (skus.isEmpty()) {
            return Map.of();
        }
        Map<String, SkuInventory> map = new HashMap<>();
        skuInventoryRepository.findBySkuIn(skus).forEach(r -> map.put(InventorySyncService.normalizeSku(r.getSku()), r));
        return map;
    }

    private String resolveThumbnailUrl(ProductDocument product, ProductVariant variant) {
        if (variant.getImageKeys() != null && !variant.getImageKeys().isEmpty()) {
            return mediaStorageService.buildPublicUrl(variant.getImageKeys().get(0));
        }
        if (product.getGallery() != null && !product.getGallery().isEmpty()) {
            ProductMediaItem first = product.getGallery().get(0);
            if (first.getObjectKey() != null) {
                return mediaStorageService.buildPublicUrl(first.getObjectKey());
            }
        }
        return null;
    }

    private static ProductVariant findVariant(ProductDocument product, String normalizedSku) {
        if (product.getVariants() == null) {
            return null;
        }
        return product.getVariants().stream()
                .filter(v -> v.getSku() != null && InventorySyncService.normalizeSku(v.getSku()).equals(normalizedSku))
                .findFirst()
                .orElse(null);
    }

    private static int findItemIndex(List<StoredCartItem> items, String normalizedSku) {
        for (int i = 0; i < items.size(); i++) {
            if (InventorySyncService.normalizeSku(items.get(i).sku()).equals(normalizedSku)) {
                return i;
            }
        }
        return -1;
    }

    private static CartDto emptyCartDto() {
        return emptyCartDto(FulfillmentType.HOME_DELIVERY);
    }

    private static CartDto emptyCartDto(FulfillmentType type) {
        return new CartDto(
                List.of(), 0, 0, ZERO_MONEY, null, null, ZERO_MONEY, type,
                ZERO_MONEY, false, null, ZERO_MONEY, false, true, null, null, List.of()
        );
    }

    private static BigDecimal scaleMoney(BigDecimal val) {
        return (val == null ? BigDecimal.ZERO : val).setScale(2, RoundingMode.HALF_UP);
    }
}
