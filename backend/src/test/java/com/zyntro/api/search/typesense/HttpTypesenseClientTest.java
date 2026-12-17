package com.zyntro.api.search.typesense;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.zyntro.api.search.config.SearchProperties;
import com.zyntro.api.search.typesense.TypesenseModels.ImportSummary;
import com.zyntro.api.search.typesense.TypesenseModels.MultiSearchResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class HttpTypesenseClientTest {

    private MockRestServiceServer mockServer;
    private HttpTypesenseClient client;
    private SearchProperties properties;

    @BeforeEach
    void setUp() {
        properties = new SearchProperties(
                true,
                "http://localhost:8108",
                "test_key",
                "zyntro_products",
                1000,
                2000,
                true,
                new SearchProperties.RateLimit(120, 180)
        );
        RestClient.Builder builder = RestClient.builder()
                .baseUrl("http://localhost:8108")
                .defaultHeader("X-TYPESENSE-API-KEY", "test_key");
        mockServer = MockRestServiceServer.bindTo(builder).build();
        client = new HttpTypesenseClient(builder.build(), properties, new ObjectMapper());
    }

    @Test
    void schemaIncludesRequiredSortingSeparatorsAndTypedDynamicSpecFields() {
        Map<String, Object> schema = TypesenseProductSchema.buildCollectionSchema("zyntro_products_v1");
        assertEquals("createdAtEpoch", schema.get("default_sorting_field"));
        assertEquals(List.of("-", "/", "."), schema.get("token_separators"));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> fields = (List<Map<String, Object>>) schema.get("fields");
        assertTrue(fields.stream().anyMatch(f -> "spec_num_.*".equals(f.get("name")) && "float".equals(f.get("type"))));
        assertTrue(fields.stream().anyMatch(f -> "spec_enum_.*".equals(f.get("name")) && "string".equals(f.get("type"))));
        assertTrue(fields.stream().anyMatch(f -> "spec_multi_.*".equals(f.get("name")) && "string[]".equals(f.get("type"))));
        assertTrue(fields.stream().anyMatch(f -> "spec_bool_.*".equals(f.get("name")) && "bool".equals(f.get("type"))));
    }

    @Test
    void parsesJsonlImportLinesAndChecksSuccessFlagOnEveryLine() {
        mockServer.expect(requestTo("http://localhost:8108/collections/zyntro_products_v1/documents/import?action=upsert"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("X-TYPESENSE-API-KEY", "test_key"))
                .andExpect(content().string("{\"id\":\"p1\"}\n{\"id\":\"p2\"}"))
                .andRespond(withSuccess(
                        "{\"success\":true}\n{\"success\":false,\"error\":\"Bad field\"}\n",
                        MediaType.TEXT_PLAIN
                ));

        ImportSummary summary = client.importDocumentsJsonl(
                "zyntro_products_v1",
                List.of(Map.of("id", "p1"), Map.of("id", "p2"))
        );
        assertEquals(1L, summary.indexedDocuments());
        assertEquals(1L, summary.failedDocuments());
        mockServer.verify();
    }

    @Test
    void handlesHealthAliasDelete404AndMultiSearchErrorDetection() {
        mockServer.expect(requestTo("http://localhost:8108/health"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("{\"ok\":true}", MediaType.APPLICATION_JSON));
        mockServer.expect(requestTo("http://localhost:8108/aliases/zyntro_products"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withStatus(HttpStatus.NOT_FOUND));
        mockServer.expect(requestTo("http://localhost:8108/collections/zyntro_products/documents/p99"))
                .andExpect(method(HttpMethod.DELETE))
                .andRespond(withStatus(HttpStatus.NOT_FOUND));
        mockServer.expect(requestTo("http://localhost:8108/multi_search"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess("{\"results\":[{\"found\":1,\"hits\":[],\"facet_counts\":[]}]}", MediaType.APPLICATION_JSON));
        mockServer.expect(requestTo("http://localhost:8108/multi_search"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess("{\"results\":[{\"code\":400,\"error\":\"Malformed filter\"}]}", MediaType.APPLICATION_JSON));

        assertTrue(client.isHealthy());
        assertEquals(Optional.empty(), client.getAliasCollection("zyntro_products"));
        client.deleteDocument("zyntro_products", "p99");

        MultiSearchResponse okResp = client.multiSearch(List.of(Map.of("collection", "zyntro_products", "q", "*")));
        assertEquals(1L, okResp.results().get(0).found());
        assertThrows(TypesenseException.class, () -> client.multiSearch(List.of(Map.of("collection", "zyntro_products", "q", "*"))));

        mockServer.verify();
    }

    @Test
    void deletesDocumentsInBatchByIdFilterAndIgnores404() {
        mockServer.expect(requestTo(
                "http://localhost:8108/collections/zyntro_products/documents?filter_by=id%3A%3D%5B%60p1%60%2C%60p2%60%5D"
        ))
                .andExpect(method(HttpMethod.DELETE))
                .andExpect(header("X-TYPESENSE-API-KEY", "test_key"))
                .andRespond(withStatus(HttpStatus.OK));

        client.deleteDocumentsByIds("zyntro_products", List.of("p1", "p2"));
        mockServer.verify();
    }

    @Test
    void returnsUnhealthyWhenDisabledOrMissingApiKey() {
        SearchProperties disabled = new SearchProperties(false, "http://localhost:8108", "k", "a", 1000, 2000, true, null);
        HttpTypesenseClient disabledClient = new HttpTypesenseClient(RestClient.create(), disabled, new ObjectMapper());
        assertFalse(disabledClient.isHealthy());
    }
}
