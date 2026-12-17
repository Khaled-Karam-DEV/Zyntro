package com.zyntro.api.search.sync;

import com.zyntro.api.product.service.ProductDeletedEvent;
import com.zyntro.api.search.service.SearchSyncService;
import com.zyntro.api.search.sync.SearchSyncEvents.BrandSearchSyncEvent;
import com.zyntro.api.search.sync.SearchSyncEvents.CategorySearchSyncEvent;
import com.zyntro.api.search.sync.SearchSyncEvents.ProductSearchSyncEvent;
import com.zyntro.api.search.sync.SearchSyncEvents.SpecTemplateSearchSyncEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

/** Keeps Typesense synchronized with MongoDB catalog mutations without ever failing primary persistence. */
@Slf4j
@Component
@RequiredArgsConstructor
public class CatalogSearchSyncListener {

    private final SearchSyncService searchSyncService;

    @Async("searchSyncExecutor")
    @EventListener
    public void onProductSynced(ProductSearchSyncEvent event) {
        if (event == null || event.productId() == null) {
            return;
        }
        try {
            searchSyncService.syncProductById(event.productId());
        } catch (RuntimeException ex) {
            log.warn("Non-fatal Typesense product sync failure for '{}': {}", event.productId(), ex.getMessage());
        }
    }

    @Async("searchSyncExecutor")
    @EventListener
    public void onProductDeleted(ProductDeletedEvent event) {
        if (event == null || event.productId() == null) {
            return;
        }
        try {
            searchSyncService.deleteProductById(event.productId().toString());
        } catch (RuntimeException ex) {
            log.warn("Non-fatal Typesense delete failure for '{}': {}", event.productId(), ex.getMessage());
        }
    }

    @Async("searchSyncExecutor")
    @EventListener
    public void onCategoryChanged(CategorySearchSyncEvent event) {
        if (event == null || event.categoryId() == null) {
            return;
        }
        try {
            searchSyncService.syncCategorySubtree(event.categoryId());
        } catch (RuntimeException ex) {
            log.warn("Non-fatal Typesense category subtree sync failure for '{}': {}", event.categoryId(), ex.getMessage());
        }
    }

    @Async("searchSyncExecutor")
    @EventListener
    public void onBrandChanged(BrandSearchSyncEvent event) {
        if (event == null || event.brandId() == null) {
            return;
        }
        try {
            searchSyncService.syncBrand(event.brandId());
        } catch (RuntimeException ex) {
            log.warn("Non-fatal Typesense brand sync failure for '{}': {}", event.brandId(), ex.getMessage());
        }
    }

    @Async("searchSyncExecutor")
    @EventListener
    public void onSpecTemplateChanged(SpecTemplateSearchSyncEvent event) {
        if (event == null || event.templateId() == null) {
            return;
        }
        try {
            searchSyncService.syncSpecTemplate(event.templateId());
        } catch (RuntimeException ex) {
            log.warn("Non-fatal Typesense spec template sync failure for '{}': {}", event.templateId(), ex.getMessage());
        }
    }
}
