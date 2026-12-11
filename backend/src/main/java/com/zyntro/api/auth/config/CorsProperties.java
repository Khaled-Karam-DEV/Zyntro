package com.zyntro.api.auth.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

@ConfigurationProperties(prefix = "zyntro.security.cors")
public record CorsProperties(
        List<String> allowedOrigins
) {
}
