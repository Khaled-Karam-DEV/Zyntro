package com.zyntro.api.common.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "zyntro.app")
public record AppProperties(
        String name,
        String frontendBaseUrl,
        String mobileDeepLinkScheme
) {
}
