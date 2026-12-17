package com.zyntro.api.search.sync;

public final class SearchSyncEvents {

    private SearchSyncEvents() {
    }

    public record ProductSearchSyncEvent(String productId) {
    }

    public record CategorySearchSyncEvent(String categoryId) {
    }

    public record BrandSearchSyncEvent(String brandId) {
    }

    public record SpecTemplateSearchSyncEvent(String templateId) {
    }
}
