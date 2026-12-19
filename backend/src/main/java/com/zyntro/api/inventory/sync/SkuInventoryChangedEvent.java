package com.zyntro.api.inventory.sync;

import java.util.Set;
import java.util.UUID;

/**
 * Published after PostgreSQL sku_inventory mutations so MongoDB variants, catalog Redis caches,
 * and Typesense documents stay synchronized after transaction commit.
 */
public record SkuInventoryChangedEvent(Set<UUID> productIds) {
}
