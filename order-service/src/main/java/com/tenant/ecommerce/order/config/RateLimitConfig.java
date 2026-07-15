package com.tenant.ecommerce.order.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Data
@Configuration
@ConfigurationProperties(prefix = "order.rate-limit")
public class RateLimitConfig {

    private int userMaxPerSecond = 5;
    private int globalMaxPerSecond = 100;
}
