package com.zyntro.api.inventory.seed;

import com.zyntro.api.inventory.domain.SkuInventory;
import com.zyntro.api.inventory.repository.SkuInventoryRepository;
import com.zyntro.api.inventory.sync.InventorySyncService;
import com.zyntro.api.product.domain.ProductDocument;
import com.zyntro.api.product.domain.ProductVariant;
import com.zyntro.api.product.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Runs right after ProductDataInitializer (@Order(20)) to seed missing SKUs from MongoDB into
 * PostgreSQL sku_inventory WITHOUT overwriting any existing live stock/price rows.
 */
@Slf4j
@Component
@Order(25)
@RequiredArgsConstructor
@ConditionalOnProperty(name = "zyntro.inventory.bootstrap-enabled", havingValue = "true", matchIfMissing = true)
public class InventoryBootstrapInitializer implements ApplicationRunner {

    private final ProductRepository productRepository;
    private final SkuInventoryRepository skuInventoryRepository;

    @Override
    public void run(ApplicationArguments args) {
        try {
            int inserted = seedMissingSkus();
            if (inserted > 0) {
                log.info("Bootstrapped {} SKU inventory rows into PostgreSQL sku_inventory (M-INV-PG).", inserted);
            }
        } catch (RuntimeException ex) {
            log.warn("SKU inventory bootstrap skipped or failed: {}", ex.getMessage());
        }
    }

    int seedMissingSkus() {
        Set<String> existingSkus = new HashSet<>();
        skuInventoryRepository.findAll().forEach(row -> existingSkus.add(InventorySyncService.normalizeSku(row.getSku())));

        List<SkuInventory> toInsert = new ArrayList<>();
        for (ProductDocument product : productRepository.findAll()) {
            UUID productId;
            try {
                productId = UUID.fromString(product.getId());
            } catch (IllegalArgumentException | NullPointerException ex) {
                continue;
            }
            if (product.getVariants() == null) {
                continue;
            }
            for (ProductVariant variant : product.getVariants()) {
                String sku = InventorySyncService.normalizeSku(variant.getSku());
                if (sku.isEmpty() || existingSkus.contains(sku)) {
                    continue;
                }
                existingSkus.add(sku);
                SkuInventory row = new SkuInventory();
                row.setSku(sku);
                row.setProductId(productId);
                row.setPrice((variant.getPrice() == null ? BigDecimal.ZERO : variant.getPrice())
                        .setScale(2, RoundingMode.HALF_UP));
                row.setCompareAtPrice(variant.getCompareAtPrice() != null
                        ? variant.getCompareAtPrice().setScale(2, RoundingMode.HALF_UP)
                        : null);
                row.setAvailableQty(Math.max(0, variant.getStockQuantity()));
                row.setReservedQty(0);
                row.setActive(variant.isActive());
                toInsert.add(row);
            }
        }
        if (!toInsert.isEmpty()) {
            skuInventoryRepository.saveAll(toInsert);
        }
        return toInsert.size();
    }
}
