package com.ecomerse.gatewayeventbus.rate_limiting.policy;

import com.ecomerse.gatewayeventbus.rate_limiting.config.RateLimitProperties;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.http.server.PathContainer;
import org.springframework.stereotype.Component;
import org.springframework.web.util.pattern.PathPattern;
import org.springframework.web.util.pattern.PathPatternParser;

import java.time.Duration;
import java.util.Comparator;
import java.util.List;

@Component
public class RateLimitPolicyResolver {

    private final RateLimitProperties properties;

    private final Cache<String, ResolvedRateLimitPolicy> policyCache;

    private final List<CompiledPolicy> policies;

    private final ResolvedRateLimitPolicy defaultPolicy;

    public RateLimitPolicyResolver(RateLimitProperties properties) {

        this.properties = properties;

        this.policyCache = Caffeine.newBuilder()
                .maximumSize(10_000)
                .expireAfterAccess(Duration.ofMinutes(10))
                .build();

        this.defaultPolicy = new ResolvedRateLimitPolicy(
                "global",
                properties.getDefaultPolicy().getCapacity(),
                properties.getDefaultPolicy().getRefillTokens(),
                properties.getDefaultPolicy().getRefillPeriod()
        );

        PathPatternParser parser = new PathPatternParser();

        this.policies = properties.getPolicies()
                .stream()
                .map(policy -> new CompiledPolicy(
                        policy.getId(),
                        policy.getMethod(),
                        parser.parse(policy.getPath()),
                        new ResolvedRateLimitPolicy(
                                policy.getId(),
                                policy.getCapacity(),
                                policy.getRefillTokens(),
                                policy.getRefillPeriod()
                        )
                ))
                .sorted(Comparator.comparing(
                        CompiledPolicy::pattern,
                        PathPattern.SPECIFICITY_COMPARATOR
                ))
                .toList();

        validatePolicies();
    }

    public ResolvedRateLimitPolicy resolve(
            String method,
            String path
    ) {

        String cacheKey = method + ":" + path;

        return policyCache.get(cacheKey, key ->
                policies.stream()
                        .filter(policy ->
                                policy.method().equals("*")
                                        || policy.method().equalsIgnoreCase(method)
                        )
                        .filter(policy ->
                                policy.pattern().matches(
                                        PathContainer.parsePath(path)
                                )
                        )
                        .map(CompiledPolicy::policy)
                        .findFirst()
                        .orElse(defaultPolicy)
        );
    }

    private void validatePolicies() {

        if (defaultPolicy.capacity() <= 0
                || defaultPolicy.refillTokens() <= 0
                || defaultPolicy.refillPeriod().isZero()
                || defaultPolicy.refillPeriod().isNegative()) {
            throw new IllegalStateException("Invalid default rate-limit policy");
        }

        for (CompiledPolicy policy : policies) {

            ResolvedRateLimitPolicy resolved = policy.policy();

            if (policy.id() == null || policy.id().isBlank()
                    || resolved.capacity() <= 0
                    || resolved.refillTokens() <= 0
                    || resolved.refillPeriod() == null
                    || resolved.refillPeriod().isZero()
                    || resolved.refillPeriod().isNegative()) {

                throw new IllegalStateException(
                        "Invalid rate-limit policy: " + policy.id()
                );
            }
        }
    }

    private record CompiledPolicy(
            String id,
            String method,
            PathPattern pattern,
            ResolvedRateLimitPolicy policy
    ) {
    }
}