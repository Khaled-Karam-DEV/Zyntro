package com.zyntro.api.search.config;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;
import java.time.Duration;

@Configuration
public class SearchConfig {

    @Bean
    @Qualifier("typesenseRestClient")
    public RestClient typesenseRestClient(SearchProperties searchProperties) {
        HttpClient httpClient = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofMillis(searchProperties.connectTimeoutMs()))
                .build();

        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(Duration.ofMillis(searchProperties.readTimeoutMs()));

        return RestClient.builder()
                .requestFactory(requestFactory)
                .baseUrl(searchProperties.baseUrl())
                .defaultHeader("X-TYPESENSE-API-KEY", searchProperties.apiKey())
                .build();
    }
}
