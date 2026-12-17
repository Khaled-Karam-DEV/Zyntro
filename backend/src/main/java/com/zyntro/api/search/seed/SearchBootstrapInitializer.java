package com.zyntro.api.search.seed;

import com.zyntro.api.search.service.SearchSyncService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Automatically populates Typesense on startup when Typesense is healthy and its alias is missing
 * or empty while MongoDB contains visible published products.
 */
@Slf4j
@Component
@Order(30)
@RequiredArgsConstructor
@ConditionalOnProperty(name = "zyntro.search.bootstrap-enabled", havingValue = "true", matchIfMissing = true)
public class SearchBootstrapInitializer implements ApplicationRunner {

    private final SearchSyncService searchSyncService;

    @Override
    public void run(ApplicationArguments args) {
        try {
            searchSyncService.bootstrapIfNeeded();
        } catch (RuntimeException ex) {
            log.warn("Search bootstrap initialization skipped or failed: {}", ex.getMessage());
        }
    }
}
