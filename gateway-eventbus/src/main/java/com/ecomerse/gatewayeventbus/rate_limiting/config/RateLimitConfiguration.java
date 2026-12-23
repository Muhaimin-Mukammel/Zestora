package com.ecomerse.gatewayeventbus.rate_limiting.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties({RateLimitProperties.class})
public class RateLimitConfiguration {
}
