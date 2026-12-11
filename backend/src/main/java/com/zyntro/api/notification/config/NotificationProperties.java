package com.zyntro.api.notification.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "zyntro.notification")
public record NotificationProperties(
        Mail mail,
        Sms sms,
        Retry retry,
        Async async
) {
    public record Mail(String provider, String fromAddress, String fromName) {
    }

    public record Sms(String provider, String senderId) {
    }

    public record Retry(int maxAttempts, long initialBackoffMs, double multiplier) {
    }

    public record Async(int corePoolSize, int maxPoolSize, int queueCapacity) {
    }
}
