package com.ecomerse.gatewayeventbus.rate_limiting;

import com.ecomerse.gatewayeventbus.rate_limiting.config.RateLimitProperties;
import com.ecomerse.gatewayeventbus.rate_limiting.policy.RateLimitPolicyResolver;
import com.ecomerse.gatewayeventbus.rate_limiting.policy.ResolvedRateLimitPolicy;
import com.ecomerse.gatewayeventbus.rate_limiting.service.RateLimitDecision;
import com.ecomerse.gatewayeventbus.rate_limiting.service.RateLimiterService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.gateway.filter.GatewayFilter;
import org.springframework.cloud.gateway.filter.factory.AbstractGatewayFilterFactory;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

@Component
public class RateLimiting extends AbstractGatewayFilterFactory<Object> {
    private final RateLimiterService rateLimiterService;
    private final RateLimitProperties rateLimitProperties;
    private final RateLimitPolicyResolver rateLimitPolicyResolver;
    private final ClientIdentityResolver identityResolver;

    public RateLimiting(RateLimitPolicyResolver rateLimitPolicyResolver,
                        RateLimitProperties rateLimitProperties,
                        RateLimiterService rateLimiterService,
                        ClientIdentityResolver identityResolver) {
        super(Object.class);
        this.rateLimitPolicyResolver = rateLimitPolicyResolver;
        this.rateLimitProperties = rateLimitProperties;
        this.rateLimiterService = rateLimiterService;
        this.identityResolver = identityResolver;
    }

    @Override
    public GatewayFilter apply(Object config) {
        return (exchange, chain) -> {
            if (!rateLimitProperties.isEnabled()) {
                return chain.filter(exchange);
            }

            String method = exchange.getRequest().getMethod().name();
            String path = exchange.getRequest().getURI().getPath();
            ResolvedRateLimitPolicy policy = rateLimitPolicyResolver.resolve(method, path);

            return identityResolver.resolve(exchange)
                    .flatMap(identity -> rateLimiterService.tryConsume(identity, policy))
                    .onErrorResume(error -> {
                        logFailure(error);
                        exchange.getResponse().setStatusCode(HttpStatus.SERVICE_UNAVAILABLE);
                        return exchange.getResponse().setComplete()
                                .then(Mono.<RateLimitDecision>empty());
                    })
                    .flatMap(decision -> {
                        var headers = exchange.getResponse().getHeaders();
                        headers.set("X-RateLimit-Limit", String.valueOf(policy.capacity()));
                        headers.set("X-RateLimit-Remaining",
                                String.valueOf((long) Math.floor(decision.remainingTokens())));

                        if (decision.allowed()) {
                            return chain.filter(exchange);
                        }

                        long retryAfterSeconds =
                                computeRetryAfterSeconds(policy, decision.remainingTokens());
                        headers.set("Retry-After", String.valueOf(retryAfterSeconds));
                        exchange.getResponse().setStatusCode(HttpStatus.TOO_MANY_REQUESTS);
                        return exchange.getResponse().setComplete();
                    });
        };
    }

    private long computeRetryAfterSeconds(ResolvedRateLimitPolicy policy, double remainingTokens) {
        double deficit = Math.max(0.0, 1.0 - remainingTokens);
        double millisPerToken = (double) policy.refillPeriod().toMillis() / policy.refillTokens();
        long waitMillis = (long) Math.ceil(deficit * millisPerToken);
        return Math.max(1L, (long) Math.ceil(waitMillis / 1_000.0));
    }

    private static final Logger log = LoggerFactory.getLogger(RateLimiting.class);

    private void logFailure(Throwable error) {
        if (error instanceof RedisConnectionFailureException
                || error instanceof QueryTimeoutException) {
            log.warn("Redis unavailable, rejecting request: {}", error.getMessage());
        } else {
            log.error("Unexpected rate limiter failure", error);
        }
    }
}
