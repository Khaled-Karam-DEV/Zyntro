package com.zyntro.api.catalog.service;

/** Checks whether products currently reference a category or brand before destructive catalog deletion. */
public interface CatalogProductUsageChecker {

    boolean hasProductsInCategory(String categoryId);

    boolean hasProductsForBrand(String brandId);
}
