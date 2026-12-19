package com.zyntro.api.delivery.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

@Configuration
@EnableConfigurationProperties(DeliveryCacheProperties.class)
public class DeliveryConfig {

    @Bean
    public Clock deliveryClock() {
        return Clock.systemUTC();
    }
}
