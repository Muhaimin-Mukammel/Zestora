package com.ecomerse.gatewayeventbus.rate_limiting.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties({RateLimitProperties.class})
public class RateLimitConfiguration {
    /*
    This class activates and registers RateLimitProperties as a Spring bean
    so that the application can read the zestora.rate-limit settings from
    the configuration files and inject them to different classes
     */
}
