package com.zyntro.api.wishlist.service;

import com.zyntro.api.cart.dto.CartDtos.CartDto;
import com.zyntro.api.cart.service.CartService;
import com.zyntro.api.catalog.domain.BrandDocument;
import com.zyntro.api.catalog.domain.CategoryDocument;
import com.zyntro.api.catalog.dto.CatalogValidationSupport;
import com.zyntro.api.catalog.repository.BrandRepository;
import com.zyntro.api.catalog.repository.CategoryRepository;
import com.zyntro.api.common.exception.AppException;
import com.zyntro.api.inventory.domain.SkuInventory;
import com.zyntro.api.inventory.repository.SkuInventoryRepository;
import com.zyntro.api.inventory.sync.InventorySyncService;
import com.zyntro.api.media.service.MediaStorageService;
import com.zyntro.api.product.domain.ProductDocument;
import com.zyntro.api.product.domain.ProductStatus;
import com.zyntro.api.product.domain.ProductVariant;
import com.zyntro.api.product.repository.ProductRepository;
import com.zyntro.api.product.service.ProductProjectionSupport;
import com.zyntro.api.wishlist.domain.WishlistItem;
import com.zyntro.api.wishlist.dto.WishlistDtos.WishlistItemDto;
import com.zyntro.api.wishlist.repository.WishlistRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class WishlistService {

    private static final int MAX_WISHLIST_ITEMS = 100;

    private final WishlistRepository wishlistRepository;
    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final BrandRepository brandRepository;
    private final SkuInventoryRepository skuInventoryRepository;
    private final MediaStorageService mediaStorageService;
    private final CartService cartService;

    @Transactional(readOnly = true)
    public List<WishlistItemDto> listWishlist(UUID userId, String rawLocale) {
        String locale = CatalogValidationSupport.normalizeLocale(rawLocale);
        boolean arabic = "ar".equals(locale);

        List<WishlistItem> rows = wishlistRepository.findByUserIdOrderByCreatedAtDesc(userId);
        if (rows.isEmpty()) {
            return List.of();
        }

        Set<String> productIds = new HashSet<>();
        rows.forEach(r -> productIds.add(r.getProductId().toString()));
        Map<String, ProductDocument> productsById = new HashMap<>();
        Set<String> brandIds = new HashSet<>();
        Set<String> categoryIds = new HashSet<>();
        Set<String> candidateSkus = new HashSet<>();

        productRepository.findAllById(productIds).forEach(p -> {
            productsById.put(p.getId(), p);
            if (p.getBrandId() != null) brandIds.add(p.getBrandId());
            if (p.getCategoryId() != null) categoryIds.add(p.getCategoryId());
            if (p.getVariants() != null) {
                p.getVariants().forEach(v -> {
                    if (v.getSku() != null) candidateSkus.add(InventorySyncService.normalizeSku(v.getSku()));
                });
            }
        });

        Map<String, BrandDocument> brandMap = new HashMap<>();
        if (!brandIds.isEmpty()) {
            brandRepository.findAllById(brandIds).forEach(b -> brandMap.put(b.getId(), b));
        }

        Map<String, CategoryDocument> categoryMap = new HashMap<>();
        if (!categoryIds.isEmpty()) {
            categoryRepository.findAllById(categoryIds).forEach(c -> {
                categoryMap.put(c.getId(), c);
                if (c.getAncestors() != null) categoryIds.addAll(c.getAncestors());
            });
            Set<String> missing = new HashSet<>(categoryIds);
            missing.removeAll(categoryMap.keySet());
            if (!missing.isEmpty()) {
                categoryRepository.findAllById(missing).forEach(c -> categoryMap.put(c.getId(), c));
            }
        }

        Map<String, SkuInventory> inventoryBySku = new HashMap<>();
        if (!candidateSkus.isEmpty()) {
            skuInventoryRepository.findBySkuIn(candidateSkus)
                    .forEach(i -> inventoryBySku.put(InventorySyncService.normalizeSku(i.getSku()), i));
        }

        List<WishlistItemDto> results = new ArrayList<>();
        for (WishlistItem row : rows) {
            ProductDocument product = productsById.get(row.getProductId().toString());
            if (product == null || product.getStatus() != ProductStatus.PUBLISHED) {
                continue;
            }
            BrandDocument brand = product.getBrandId() != null ? brandMap.get(product.getBrandId()) : null;
            CategoryDocument category = product.getCategoryId() != null ? categoryMap.get(product.getCategoryId()) : null;
            if (brand == null || !brand.isActive()
                    || !ProductProjectionSupport.isCategoryHierarchyActive(category, categoryMap)) {
                continue;
            }
            ProductVariant variant = resolveVariant(product, row.getPreferredSku());
            if (variant == null) {
                continue;
            }
            String sku = InventorySyncService.normalizeSku(variant.getSku());
            SkuInventory inv = inventoryBySku.get(sku);
            BigDecimal price = inv != null ? inv.getPrice() : variant.getPrice();
            BigDecimal compareAt = inv != null ? inv.getCompareAtPrice() : variant.getCompareAtPrice();
            int qty = inv != null ? Math.max(0, inv.getAvailableQty()) : Math.max(0, variant.getStockQuantity());

            String imageUrl = (product.getGallery() != null && !product.getGallery().isEmpty())
                    ? mediaStorageService.buildPublicUrl(product.getGallery().get(0).getObjectKey())
                    : null;

            results.add(new WishlistItemDto(
                    row.getId(),
                    row.getProductId(),
                    product.getSlug(),
                    sku,
                    arabic ? CatalogValidationSupport.fallbackText(product.getNameAr(), product.getNameEn()) : product.getNameEn(),
                    arabic ? CatalogValidationSupport.fallbackText(brand.getNameAr(), brand.getNameEn()) : brand.getNameEn(),
                    imageUrl,
                    (price == null ? BigDecimal.ZERO : price).setScale(2, RoundingMode.HALF_UP),
                    compareAt != null ? compareAt.setScale(2, RoundingMode.HALF_UP) : null,
                    qty,
                    qty > 0 && (inv == null || inv.isActive()),
                    row.getCreatedAt()
            ));
        }
        return results;
    }

    @Transactional
    public WishlistItemDto addToWishlist(UUID userId, UUID productId, String rawPreferredSku, String rawLocale) {
        ProductDocument product = productRepository.findById(productId.toString())
                .filter(p -> p.getStatus() == ProductStatus.PUBLISHED)
                .orElseThrow(() -> new AppException("PRODUCT_NOT_FOUND", "Product not found.", HttpStatus.NOT_FOUND));

        BrandDocument brand = product.getBrandId() != null
                ? brandRepository.findById(product.getBrandId()).orElse(null)
                : null;
        CategoryDocument category = product.getCategoryId() != null
                ? categoryRepository.findById(product.getCategoryId()).orElse(null)
                : null;
        Map<String, CategoryDocument> categoryMap = new HashMap<>();
        if (category != null) {
            categoryMap.put(category.getId(), category);
            if (category.getAncestors() != null && !category.getAncestors().isEmpty()) {
                categoryRepository.findAllById(category.getAncestors())
                        .forEach(c -> categoryMap.put(c.getId(), c));
            }
        }
        if (brand == null || !brand.isActive()
                || !ProductProjectionSupport.isCategoryHierarchyActive(category, categoryMap)) {
            throw new AppException("PRODUCT_NOT_FOUND", "Product not found.", HttpStatus.NOT_FOUND);
        }

        ProductVariant variant = resolveVariant(product, rawPreferredSku);
        if (variant == null) {
            throw new AppException("VARIANT_NOT_FOUND", "No active variant available for this product.", HttpStatus.BAD_REQUEST);
        }
        String normalizedSku = InventorySyncService.normalizeSku(variant.getSku());

        WishlistItem item = wishlistRepository.findByUserIdAndProductId(userId, productId)
                .orElseGet(() -> {
                    if (wishlistRepository.countByUserId(userId) >= MAX_WISHLIST_ITEMS) {
                        throw new AppException(
                                "WISHLIST_FULL",
                                "Wishlist cannot contain more than " + MAX_WISHLIST_ITEMS + " items.",
                                HttpStatus.BAD_REQUEST
                        );
                    }
                    WishlistItem fresh = new WishlistItem();
                    fresh.setUserId(userId);
                    fresh.setProductId(productId);
                    return fresh;
                });
        item.setPreferredSku(normalizedSku);
        wishlistRepository.save(item);

        return listWishlist(userId, rawLocale).stream()
                .filter(w -> w.productId().equals(productId))
                .findFirst()
                .orElseThrow(() -> new AppException("PRODUCT_NOT_FOUND", "Product is no longer available.", HttpStatus.NOT_FOUND));
    }

    @Transactional
    public void removeFromWishlist(UUID userId, UUID productId) {
        wishlistRepository.deleteByUserIdAndProductId(userId, productId);
    }

    @Transactional
    public CartDto moveToCart(UUID userId, UUID productId, String rawLocale) {
        WishlistItem item = wishlistRepository.findByUserIdAndProductId(userId, productId)
                .orElseThrow(() -> new AppException("WISHLIST_ITEM_NOT_FOUND", "Wishlist item not found.", HttpStatus.NOT_FOUND));
        String sku = item.getPreferredSku();
        if (sku == null || sku.isBlank()) {
            ProductDocument product = productRepository.findById(productId.toString())
                    .orElseThrow(() -> new AppException("PRODUCT_NOT_FOUND", "Product not found.", HttpStatus.NOT_FOUND));
            ProductVariant variant = resolveVariant(product, null);
            if (variant == null) {
                throw new AppException("VARIANT_NOT_FOUND", "No active variant available.", HttpStatus.BAD_REQUEST);
            }
            sku = InventorySyncService.normalizeSku(variant.getSku());
        }
        CartDto cart = cartService.addItem(userId, null, sku, 1, rawLocale);
        wishlistRepository.deleteByUserIdAndProductId(userId, productId);
        return cart;
    }

    private static ProductVariant resolveVariant(ProductDocument product, String preferredSku) {
        List<ProductVariant> active = ProductProjectionSupport.activeVariantsOf(product);
        if (active.isEmpty()) {
            return null;
        }
        if (preferredSku != null && !preferredSku.isBlank()) {
            String target = InventorySyncService.normalizeSku(preferredSku);
            return active.stream()
                    .filter(v -> v.getSku() != null && InventorySyncService.normalizeSku(v.getSku()).equals(target))
                    .findFirst()
                    .orElse(active.get(0));
        }
        return active.stream().filter(ProductVariant::isDefaultVariant).findFirst().orElse(active.get(0));
    }
}
