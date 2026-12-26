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
import java.util.HashSet;
import java.util.List;
import java.util.Set;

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

    public ResolvedRateLimitPolicy resolve(String method, String path) {
        String cacheKey = method + " " + path;
        return policyCache.get(cacheKey, key -> findPolicy(method, path));
    }

    private ResolvedRateLimitPolicy findPolicy(String method, String path) {
        PathContainer container = PathContainer.parsePath(path);

        for (CompiledPolicy compiled : policies) {
            boolean methodMatches = compiled.method().equals("*")
                    || compiled.method().equalsIgnoreCase(method);

            if (methodMatches && compiled.pattern().matches(container)) {
                return compiled.policy();
            }
        }
        return defaultPolicy;
    }

    private void validatePolicies() {
        if (defaultPolicy.capacity() <= 0
                || defaultPolicy.refillTokens() <= 0
                || defaultPolicy.refillTokens() > defaultPolicy.capacity()
                || defaultPolicy.refillPeriod() == null
                || defaultPolicy.refillPeriod().isZero()
                || defaultPolicy.refillPeriod().isNegative()) {
            throw new IllegalStateException(String.format(
                    "Invalid default rate-limit policy: capacity=%d, refillTokens=%d, refillPeriod=%s",
                    defaultPolicy.capacity(), defaultPolicy.refillTokens(), defaultPolicy.refillPeriod()
            ));
        }

        Set<String> ids = new HashSet<>();
        for (CompiledPolicy policy : policies) {
            ResolvedRateLimitPolicy resolved = policy.policy();

            if (policy.id() == null || policy.id().isBlank()
                    || resolved.capacity() <= 0
                    || resolved.refillTokens() <= 0
                    || resolved.refillTokens() > resolved.capacity()
                    || resolved.refillPeriod() == null
                    || resolved.refillPeriod().isZero()
                    || resolved.refillPeriod().isNegative()) {

                throw new IllegalStateException(String.format(
                        "Invalid rate-limit policy '%s': capacity=%d, refillTokens=%d, refillPeriod=%s",
                        policy.id(), resolved.capacity(), resolved.refillTokens(), resolved.refillPeriod()
                ));
            }

            if (!ids.add(policy.id())) {
                throw new IllegalStateException("Duplicate rate-limit policy id: " + policy.id());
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