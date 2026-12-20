package com.zyntro.api.observability;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "zyntro.observability")
public record ObservabilityProperties(
        String prometheusScrapeToken,
        String sentryDsn
) {
    public ObservabilityProperties {
        prometheusScrapeToken = prometheusScrapeToken == null ? "" : prometheusScrapeToken.trim();
        sentryDsn = sentryDsn == null ? "" : sentryDsn.trim();
    }
}
