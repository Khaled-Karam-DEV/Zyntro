package com.zyntro.api.search.typesense;

import com.zyntro.api.search.typesense.TypesenseModels.CollectionInfo;
import com.zyntro.api.search.typesense.TypesenseModels.ImportSummary;
import com.zyntro.api.search.typesense.TypesenseModels.MultiSearchResponse;

import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface TypesenseClient {

    boolean isHealthy();

    Optional<String> getAliasCollection(String aliasName);

    void upsertAlias(String aliasName, String collectionName);

    Optional<CollectionInfo> getCollection(String collectionName);

    List<CollectionInfo> listCollections();

    void createCollection(Map<String, Object> schema);

    void deleteCollectionQuietly(String collectionName);

    void upsertDocument(String collectionOrAlias, Map<String, Object> document);

    void deleteDocument(String collectionOrAlias, String documentId);

    default void deleteDocumentsByIds(String collectionOrAlias, List<String> documentIds) {
        if (documentIds == null || documentIds.isEmpty()) {
            return;
        }
        for (String documentId : documentIds) {
            if (documentId != null && !documentId.isBlank()) {
                deleteDocument(collectionOrAlias, documentId);
            }
        }
    }

    ImportSummary importDocumentsJsonl(String collectionName, List<Map<String, Object>> documents);

    void upsertSynonym(String collectionName, String synonymId, List<String> synonyms);

    int countSynonyms(String collectionName);

    MultiSearchResponse multiSearch(List<Map<String, Object>> searches);
}
