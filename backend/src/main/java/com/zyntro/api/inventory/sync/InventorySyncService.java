package com.zyntro.api.inventory.sync;

import com.zyntro.api.catalog.cache.CatalogCacheService;
import com.zyntro.api.inventory.domain.SkuInventory;
import com.zyntro.api.inventory.repository.SkuInventoryRepository;
import com.zyntro.api.product.domain.ProductDocument;
import com.zyntro.api.product.domain.ProductVariant;
import com.zyntro.api.product.repository.ProductRepository;
import com.zyntro.api.search.sync.SearchSyncEvents.ProductSearchSyncEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class InventorySyncService {

    private final SkuInventoryRepository skuInventoryRepository;
    private final ProductRepository productRepository;
    private final CatalogCacheService catalogCacheService;

    @Autowired(required = false)
    private ApplicationEventPublisher eventPublisher;

    /**
     * Upserts PostgreSQL authoritative sku_inventory rows when an Admin creates or updates a product
     * in MongoDB. Deactivates SKUs that were removed from the product.
     */
    @Transactional
    public void syncFromProductDocument(ProductDocument product) {
        if (product == null || product.getId() == null) {
            return;
        }
        UUID productId = parseUuidOrNull(product.getId());
        if (productId == null) {
            return;
        }

        List<SkuInventory> existingRows = skuInventoryRepository.findByProductId(productId);
        Map<String, SkuInventory> bySku = new HashMap<>();
        existingRows.forEach(r -> bySku.put(normalizeSku(r.getSku()), r));

        Set<String> keptSkus = new HashSet<>();
        if (product.getVariants() != null) {
            for (ProductVariant variant : product.getVariants()) {
                if (variant.getSku() == null || variant.getSku().isBlank()) {
                    continue;
                }
                String normalizedSku = normalizeSku(variant.getSku());
                keptSkus.add(normalizedSku);

                SkuInventory row = bySku.getOrDefault(normalizedSku, new SkuInventory());
                row.setSku(normalizedSku);
                row.setProductId(productId);
                row.setPrice(scaleMoney(variant.getPrice()));
                row.setCompareAtPrice(variant.getCompareAtPrice() != null ? scaleMoney(variant.getCompareAtPrice()) : null);
                row.setAvailableQty(Math.max(0, variant.getStockQuantity()));
                row.setActive(variant.isActive());
                skuInventoryRepository.save(row);
            }
        }

        for (SkuInventory existing : existingRows) {
            String normalizedExisting = normalizeSku(existing.getSku());
            if (isPartnerOfferSku(normalizedExisting)) {
                continue;
            }
            if (!keptSkus.contains(normalizedExisting) && existing.isActive()) {
                existing.setActive(false);
                existing.setAvailableQty(0);
                skuInventoryRepository.save(existing);
            }
        }
    }

    @Transactional
    public void deactivateForDeletedProduct(String productIdRaw) {
        UUID productId = parseUuidOrNull(productIdRaw);
        if (productId != null) {
            skuInventoryRepository.deactivateByProductId(productId);
        }
    }

    /**
     * Propagates committed PostgreSQL stock changes back into MongoDB ProductDocument.variants[],
     * bumps catalog Redis generation cache, and notifies Typesense search sync.
     */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onInventoryChanged(SkuInventoryChangedEvent event) {
        if (event == null || event.productIds() == null || event.productIds().isEmpty()) {
            return;
        }
        boolean anyChanged = false;
        for (UUID productId : event.productIds()) {
            try {
                if (propagateProductStockToMongo(productId)) {
                    anyChanged = true;
                    if (eventPublisher != null) {
                        eventPublisher.publishEvent(new ProductSearchSyncEvent(productId.toString()));
                    }
                }
            } catch (RuntimeException ex) {
                log.warn("Failed to propagate sku_inventory change to Mongo/Typesense for product {}: {}",
                        productId, ex.getMessage());
            }
        }
        if (anyChanged) {
            catalogCacheService.evictAll();
        }
    }

    boolean propagateProductStockToMongo(UUID productId) {
        List<SkuInventory> rows = skuInventoryRepository.findByProductId(productId);
        if (rows.isEmpty()) {
            return false;
        }
        ProductDocument product = productRepository.findById(productId.toString()).orElse(null);
        if (product == null || product.getVariants() == null) {
            return false;
        }
        Map<String, SkuInventory> bySku = new HashMap<>();
        rows.forEach(r -> {
            String normalized = normalizeSku(r.getSku());
            if (!isPartnerOfferSku(normalized)) {
                bySku.put(normalized, r);
            }
        });

        boolean modified = false;
        boolean anyInStock = false;
        for (ProductVariant variant : product.getVariants()) {
            if (variant.getSku() != null) {
                SkuInventory row = bySku.get(normalizeSku(variant.getSku()));
                if (row != null && variant.getStockQuantity() != row.getAvailableQty()) {
                    variant.setStockQuantity(row.getAvailableQty());
                    modified = true;
                }
            }
            if (variant.isActive() && variant.getStockQuantity() > 0) {
                anyInStock = true;
            }
        }
        if (product.isInStock() != anyInStock) {
            product.setInStock(anyInStock);
            modified = true;
        }
        if (modified) {
            productRepository.save(product);
        }
        return modified;
    }

    public static String normalizeSku(String raw) {
        return raw == null ? "" : raw.trim().toUpperCase(Locale.ROOT);
    }

    public static boolean isPartnerOfferSku(String sku) {
        return sku != null && sku.toUpperCase(Locale.ROOT).contains("__SLR_");
    }

    private static BigDecimal scaleMoney(BigDecimal value) {
        return (value == null ? BigDecimal.ZERO : value).setScale(2, RoundingMode.HALF_UP);
    }

    private static UUID parseUuidOrNull(String raw) {
        try {
            return UUID.fromString(raw);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }
}
