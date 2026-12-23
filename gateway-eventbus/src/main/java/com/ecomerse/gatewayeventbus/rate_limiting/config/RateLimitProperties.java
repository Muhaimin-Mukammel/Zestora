package com.ecomerse.gatewayeventbus.rate_limiting.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/*
    Default policy applies to all paths which does not have a specific policy ( policy ). It is a mechanism
    to give each path different capacity, refill time according to there weight and load.

    Priority of specific policy ( policy ) > Priority of default policy
 */

@Getter
@Setter
@ConfigurationProperties(prefix = "zestora.rate-limit")
public class RateLimitProperties {
    private boolean enabled = true;
    private String keyPrefix = "zestora:rate-limit:";
    private Duration timeout = Duration.ofMinutes(10);
    private DefaultPolicy defaultPolicy = new DefaultPolicy();
    private List<Policy> policies = new ArrayList<>();

    @Getter
    @Setter
    public class DefaultPolicy {
        private long capacity = 20;
        private long refillTokens = 20;
        private Duration refillPeriod = Duration.ofMinutes(1);
    }

    @Getter
    @Setter
    public class Policy {
        private String id;
        private String path;
        private String method = "*";
        private long capacity;
        private long refillTokens;
        private Duration refillPeriod;
    }
}

