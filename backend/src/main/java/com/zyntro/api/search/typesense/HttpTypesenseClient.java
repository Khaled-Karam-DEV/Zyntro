package com.zyntro.api.search.typesense;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zyntro.api.search.config.SearchProperties;
import com.zyntro.api.search.typesense.TypesenseModels.AliasResponse;
import com.zyntro.api.search.typesense.TypesenseModels.CollectionInfo;
import com.zyntro.api.search.typesense.TypesenseModels.HealthResponse;
import com.zyntro.api.search.typesense.TypesenseModels.ImportSummary;
import com.zyntro.api.search.typesense.TypesenseModels.MultiSearchResponse;
import com.zyntro.api.search.typesense.TypesenseModels.SearchResult;
import com.zyntro.api.search.typesense.TypesenseModels.SynonymsListResponse;
import com.zyntro.api.search.util.SearchTextNormalizer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@Slf4j
@Component
public class HttpTypesenseClient implements TypesenseClient {

    private static final int IMPORT_BATCH_SIZE = 500;
    private static final int DELETE_BATCH_SIZE = 100;

    private final RestClient restClient;
    private final SearchProperties searchProperties;
    private final ObjectMapper objectMapper;

    public HttpTypesenseClient(
            @Qualifier("typesenseRestClient") RestClient restClient,
            SearchProperties searchProperties,
            ObjectMapper objectMapper
    ) {
        this.restClient = restClient;
        this.searchProperties = searchProperties;
        this.objectMapper = objectMapper;
    }

    @Override
    public boolean isHealthy() {
        if (!searchProperties.isConfigured()) {
            return false;
        }
        try {
            HealthResponse health = restClient.get()
                    .uri("/health")
                    .retrieve()
                    .body(HealthResponse.class);
            return health != null && health.ok();
        } catch (RuntimeException ex) {
            log.debug("Typesense health check failed: {}", ex.getMessage());
            return false;
        }
    }

    @Override
    public Optional<String> getAliasCollection(String aliasName) {
        requireConfigured();
        try {
            AliasResponse response = restClient.get()
                    .uri("/aliases/{aliasName}", aliasName)
                    .retrieve()
                    .body(AliasResponse.class);
            if (response == null || response.collectionName() == null || response.collectionName().isBlank()) {
                return Optional.empty();
            }
            return Optional.of(response.collectionName());
        } catch (HttpClientErrorException.NotFound ex) {
            return Optional.empty();
        } catch (RuntimeException ex) {
            throw new TypesenseException("Failed to inspect Typesense alias '" + aliasName + "': " + ex.getMessage(), ex);
        }
    }

    @Override
    public void upsertAlias(String aliasName, String collectionName) {
        requireConfigured();
        try {
            restClient.put()
                    .uri("/aliases/{aliasName}", aliasName)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("collection_name", collectionName))
                    .retrieve()
                    .toBodilessEntity();
        } catch (RuntimeException ex) {
            throw new TypesenseException("Failed to upsert Typesense alias '" + aliasName + "': " + ex.getMessage(), ex);
        }
    }

    @Override
    public Optional<CollectionInfo> getCollection(String collectionName) {
        requireConfigured();
        try {
            CollectionInfo info = restClient.get()
                    .uri("/collections/{collectionName}", collectionName)
                    .retrieve()
                    .body(CollectionInfo.class);
            return Optional.ofNullable(info);
        } catch (HttpClientErrorException.NotFound ex) {
            return Optional.empty();
        } catch (RuntimeException ex) {
            throw new TypesenseException("Failed to inspect Typesense collection '" + collectionName + "': " + ex.getMessage(), ex);
        }
    }

    @Override
    public List<CollectionInfo> listCollections() {
        requireConfigured();
        try {
            List<CollectionInfo> result = restClient.get()
                    .uri("/collections")
                    .retrieve()
                    .body(new ParameterizedTypeReference<List<CollectionInfo>>() {});
            return result == null ? List.of() : result;
        } catch (RuntimeException ex) {
            throw new TypesenseException("Failed to list Typesense collections: " + ex.getMessage(), ex);
        }
    }

    @Override
    public void createCollection(Map<String, Object> schema) {
        requireConfigured();
        try {
            restClient.post()
                    .uri("/collections")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(schema)
                    .retrieve()
                    .toBodilessEntity();
        } catch (RuntimeException ex) {
            throw new TypesenseException("Failed to create Typesense collection: " + ex.getMessage(), ex);
        }
    }

    @Override
    public void deleteCollectionQuietly(String collectionName) {
        if (!searchProperties.isConfigured() || collectionName == null || collectionName.isBlank()) {
            return;
        }
        try {
            restClient.delete()
                    .uri("/collections/{collectionName}", collectionName)
                    .retrieve()
                    .toBodilessEntity();
        } catch (HttpClientErrorException.NotFound ignored) {
            // Already removed
        } catch (RuntimeException ex) {
            log.warn("Failed to delete stale Typesense collection '{}': {}", collectionName, ex.getMessage());
        }
    }

    @Override
    public void upsertDocument(String collectionOrAlias, Map<String, Object> document) {
        requireConfigured();
        try {
            restClient.post()
                    .uri("/collections/{name}/documents?action=upsert", collectionOrAlias)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(document)
                    .retrieve()
                    .toBodilessEntity();
        } catch (RuntimeException ex) {
            throw new TypesenseException("Failed to upsert document into '" + collectionOrAlias + "': " + ex.getMessage(), ex);
        }
    }

    @Override
    public void deleteDocument(String collectionOrAlias, String documentId) {
        requireConfigured();
        try {
            restClient.delete()
                    .uri("/collections/{name}/documents/{id}", collectionOrAlias, documentId)
                    .retrieve()
                    .toBodilessEntity();
        } catch (HttpClientErrorException.NotFound ignored) {
            // Document not present in index
        } catch (RuntimeException ex) {
            throw new TypesenseException("Failed to delete document '" + documentId + "' from '" + collectionOrAlias + "': " + ex.getMessage(), ex);
        }
    }

    @Override
    public void deleteDocumentsByIds(String collectionOrAlias, List<String> documentIds) {
        if (documentIds == null || documentIds.isEmpty()) {
            return;
        }
        requireConfigured();
        for (int start = 0; start < documentIds.size(); start += DELETE_BATCH_SIZE) {
            int end = Math.min(documentIds.size(), start + DELETE_BATCH_SIZE);
            String joinedIds = documentIds.subList(start, end).stream()
                    .filter(id -> id != null && !id.isBlank())
                    .map(SearchTextNormalizer::escapeFilterValue)
                    .collect(Collectors.joining(","));
            if (joinedIds.isEmpty()) {
                continue;
            }
            String filterBy = "id:=[" + joinedIds + "]";
            try {
                restClient.delete()
                        .uri(uriBuilder -> uriBuilder
                                .path("/collections/{name}/documents")
                                .queryParam("filter_by", "{filterBy}")
                                .build(collectionOrAlias, filterBy))
                        .retrieve()
                        .toBodilessEntity();
            } catch (HttpClientErrorException.NotFound ignored) {
                // Collection or documents not present in index
            } catch (RuntimeException ex) {
                throw new TypesenseException(
                        "Failed to batch delete documents from '" + collectionOrAlias + "': " + ex.getMessage(), ex
                );
            }
        }
    }

    @Override
    public ImportSummary importDocumentsJsonl(String collectionName, List<Map<String, Object>> documents) {
        requireConfigured();
        if (documents == null || documents.isEmpty()) {
            return new ImportSummary(0L, 0L);
        }

        long indexed = 0;
        long failed = 0;

        for (int start = 0; start < documents.size(); start += IMPORT_BATCH_SIZE) {
            int end = Math.min(documents.size(), start + IMPORT_BATCH_SIZE);
            List<Map<String, Object>> batch = documents.subList(start, end);
            String jsonlPayload = serializeJsonl(batch);
            String responseBody;
            try {
                responseBody = restClient.post()
                        .uri("/collections/{name}/documents/import?action=upsert", collectionName)
                        .contentType(new MediaType("text", "plain", StandardCharsets.UTF_8))
                        .body(jsonlPayload)
                        .retrieve()
                        .body(String.class);
            } catch (RuntimeException ex) {
                throw new TypesenseException("JSONL bulk import failed for '" + collectionName + "': " + ex.getMessage(), ex);
            }

            if (responseBody == null || responseBody.isBlank()) {
                throw new TypesenseException("Typesense returned empty response for JSONL import into '" + collectionName + "'.");
            }

            String[] lines = responseBody.split("\\r?\\n");
            int parsedLines = 0;
            for (String rawLine : lines) {
                if (rawLine == null || rawLine.isBlank()) {
                    continue;
                }
                parsedLines++;
                try {
                    JsonNode node = objectMapper.readTree(rawLine);
                    boolean success = node.path("success").asBoolean(false);
                    if (success) {
                        indexed++;
                    } else {
                        failed++;
                        if (failed <= 5) {
                            log.warn("Typesense JSONL document import failed: {}", node.path("error").asText("unknown error"));
                        }
                    }
                } catch (JsonProcessingException ex) {
                    failed++;
                    if (failed <= 5) {
                        log.warn("Unparseable Typesense JSONL response line: {}", ex.getMessage());
                    }
                }
            }
            if (parsedLines < batch.size()) {
                long missing = batch.size() - parsedLines;
                failed += missing;
                log.warn("Typesense JSONL response returned {} line(s) for batch of {}.", parsedLines, batch.size());
            }
        }

        return new ImportSummary(indexed, failed);
    }

    @Override
    public void upsertSynonym(String collectionName, String synonymId, List<String> synonyms) {
        requireConfigured();
        try {
            restClient.put()
                    .uri("/collections/{name}/synonyms/{id}", collectionName, synonymId)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("synonyms", synonyms))
                    .retrieve()
                    .toBodilessEntity();
        } catch (RuntimeException ex) {
            throw new TypesenseException("Failed to upsert synonym '" + synonymId + "': " + ex.getMessage(), ex);
        }
    }

    @Override
    public int countSynonyms(String collectionName) {
        requireConfigured();
        try {
            SynonymsListResponse resp = restClient.get()
                    .uri("/collections/{name}/synonyms", collectionName)
                    .retrieve()
                    .body(SynonymsListResponse.class);
            if (resp == null || resp.synonyms() == null) {
                return 0;
            }
            return resp.synonyms().size();
        } catch (HttpClientErrorException.NotFound ex) {
            return 0;
        } catch (RuntimeException ex) {
            throw new TypesenseException("Failed to list synonyms for '" + collectionName + "': " + ex.getMessage(), ex);
        }
    }

    @Override
    public MultiSearchResponse multiSearch(List<Map<String, Object>> searches) {
        requireConfigured();
        try {
            MultiSearchResponse response = restClient.post()
                    .uri("/multi_search")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("searches", searches))
                    .retrieve()
                    .body(MultiSearchResponse.class);
            if (response == null || response.results() == null) {
                throw new TypesenseException("Typesense multi_search returned empty response.");
            }
            for (SearchResult result : response.results()) {
                if (result.error() != null && !result.error().isBlank()) {
                    throw new TypesenseException("Typesense multi_search sub-query error (" + result.code() + "): " + result.error());
                }
            }
            return response;
        } catch (TypesenseException ex) {
            throw ex;
        } catch (RuntimeException ex) {
            throw new TypesenseException("Typesense multi_search request failed: " + ex.getMessage(), ex);
        }
    }

    private String serializeJsonl(List<Map<String, Object>> batch) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < batch.size(); i++) {
            try {
                if (i > 0) {
                    sb.append('\n');
                }
                sb.append(objectMapper.writeValueAsString(batch.get(i)));
            } catch (JsonProcessingException ex) {
                throw new TypesenseException("Failed to serialize product document to JSONL: " + ex.getMessage(), ex);
            }
        }
        return sb.toString();
    }

    private void requireConfigured() {
        if (!searchProperties.isConfigured()) {
            throw new TypesenseException("Typesense search is disabled or API key is not configured.");
        }
    }
}
