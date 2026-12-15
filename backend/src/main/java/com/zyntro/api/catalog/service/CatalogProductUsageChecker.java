package com.zyntro.api.catalog.service;

import java.util.Set;

/** Checks catalog product usage and synchronizes denormalized product category paths on structural tree moves. */
public interface CatalogProductUsageChecker {

    boolean hasProductsInCategory(String categoryId);

    boolean hasProductsForBrand(String brandId);

    default void onCategoryReparented(String movedCategoryId, Set<String> affectedAncestorIds) {
    }
}
