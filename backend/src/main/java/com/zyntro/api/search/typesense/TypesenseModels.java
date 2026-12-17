package com.zyntro.api.search.typesense;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;
import java.util.Map;

public final class TypesenseModels {

    private TypesenseModels() {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record HealthResponse(boolean ok) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record AliasResponse(
            String name,
            @JsonProperty("collection_name") String collectionName
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record CollectionInfo(
            String name,
            @JsonProperty("num_documents") long numDocuments
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record SynonymsListResponse(
            List<Map<String, Object>> synonyms
    ) {
    }

    public record ImportSummary(
            long indexedDocuments,
            long failedDocuments
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record MultiSearchResponse(
            List<SearchResult> results
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record SearchResult(
            long found,
            int page,
            @JsonProperty("search_time_ms") long searchTimeMs,
            List<Hit> hits,
            @JsonProperty("facet_counts") List<FacetCount> facetCounts,
            Integer code,
            String error
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Hit(
            Map<String, Object> document,
            @JsonProperty("text_match") Long textMatch
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record FacetCount(
            @JsonProperty("field_name") String fieldName,
            List<FacetValueCount> counts,
            FacetStats stats
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record FacetValueCount(
            String value,
            long count
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record FacetStats(
            Double min,
            Double max,
            @JsonProperty("total_values") Long totalValues
    ) {
    }
}
