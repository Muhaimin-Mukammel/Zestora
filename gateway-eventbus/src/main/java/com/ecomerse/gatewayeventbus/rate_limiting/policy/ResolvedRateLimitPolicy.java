package com.ecomerse.gatewayeventbus.rate_limiting.policy;

import java.time.Duration;

public record ResolvedRateLimitPolicy(
        String id,
        long capacity,
        long refillTokens,
        Duration refillPeriod
) {
}
