package com.zyntro.api.product.service;

import java.util.UUID;

/** Published after a MongoDB product document is deleted so relational reviews can be cleaned up without cyclic coupling. */
public record ProductDeletedEvent(UUID productId) {
}
