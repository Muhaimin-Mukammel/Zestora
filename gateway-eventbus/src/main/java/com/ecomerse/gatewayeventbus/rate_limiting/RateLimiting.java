package com.ecomerse.gatewayeventbus.rate_limiting;

import com.ecomerse.gatewayeventbus.rate_limiting.config.RateLimitProperties;
import com.ecomerse.gatewayeventbus.rate_limiting.policy.RateLimitPolicyResolver;
import com.ecomerse.gatewayeventbus.rate_limiting.policy.ResolvedRateLimitPolicy;
import com.ecomerse.gatewayeventbus.rate_limiting.service.RateLimiterService;
import org.springframework.cloud.gateway.filter.GatewayFilter;
import org.springframework.cloud.gateway.filter.factory.AbstractGatewayFilterFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.net.InetSocketAddress;
import java.util.Objects;

@Component
public class RateLimiting extends AbstractGatewayFilterFactory<Object> {
    private final RateLimiterService rateLimiterService;
    private final RateLimitProperties rateLimitProperties;
    private final RateLimitPolicyResolver rateLimitPolicyResolver;

    public RateLimiting(RateLimitPolicyResolver rateLimitPolicyResolver,
                        RateLimitProperties rateLimitProperties,
                        RateLimiterService rateLimiterService) {
        super(Object.class);
        this.rateLimitPolicyResolver = rateLimitPolicyResolver;
        this.rateLimitProperties = rateLimitProperties;
        this.rateLimiterService = rateLimiterService;
    }

    @Override
    public GatewayFilter apply(Object config) {
        return  (exchange, chain) -> {
            if(!rateLimitProperties.isEnabled()) {
                return chain.filter(exchange);
            }
            String method = exchange.getRequest().getMethod().name();
            String path = exchange.getRequest().getURI().getPath();
            ResolvedRateLimitPolicy policy = rateLimitPolicyResolver.resolve(method, path);
            String identity = resolveClientIp(exchange.getRequest().getRemoteAddress());

            return rateLimiterService
                    .tryConsume(identity, policy)
                    .flatMap(allowed -> {
                        var headers = exchange.getRequest().getHeaders();

                        headers.set(
                                "X-RateLimit-Limit",
                                String.valueOf(policy.capacity())
                        );

                        if(allowed) {
                            return chain.filter(exchange);
                        }

                        headers.set(
                                "Retry-After",
                                String.valueOf(
                                        Math.max(1,
                                                (long) Math.ceil(
                                                        (double) policy.refillPeriod().toMillis() / policy.refillTokens() / 1_000)
                                )
                            )
                        );

                        exchange.getResponse().setStatusCode(
                                HttpStatus.TOO_MANY_REQUESTS
                        );

                        return exchange.getResponse().setComplete();
                    })
                    .onErrorResume(error -> {

                        exchange.getResponse().setStatusCode(
                                HttpStatus.SERVICE_UNAVAILABLE
                        );

                        return exchange.getResponse().setComplete();
                    });
        };
    }

    private String resolveClientIp(InetSocketAddress remoteAddress) {
        if(remoteAddress == null || remoteAddress.getAddress() == null) {
            return "unknown";
        }

        return Objects.requireNonNull(
                remoteAddress.getAddress().getHostAddress()
        );
    }
}
