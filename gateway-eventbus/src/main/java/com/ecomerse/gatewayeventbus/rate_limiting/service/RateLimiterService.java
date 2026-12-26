package com.ecomerse.gatewayeventbus.rate_limiting.service;

import com.ecomerse.gatewayeventbus.rate_limiting.config.RateLimitProperties;
import com.ecomerse.gatewayeventbus.rate_limiting.policy.ResolvedRateLimitPolicy;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.util.Base64;
import java.util.List;

import static java.nio.charset.StandardCharsets.UTF_8;

@Service
public class RateLimiterService {
    /*
     Here, a Lua script is used to implement token-bucket algorithm inside redis.
     Lua script is used because Lua scripts in Redis execute atomically
     */

    private static final String TOKEN_BUCKET_SCRIPT = """
            local capacity = tonumber(ARGV[1])
            local refill_tokens = tonumber(ARGV[2])
            local refill_period = tonumber(ARGV[3])
            local timeout = tonumber(ARGV[4])

            local time = redis.call('TIME')

            local now = tonumber(time[1]) * 1000
                     + math.floor(tonumber(time[2]) / 1000)

            local state = redis.call(
                'HMGET',
                KEYS[1],
                'tokens',
                'last_refill'
            )

            local tokens
            local last_refill

            if not state[1] then
                tokens = capacity
                last_refill = now
            else
                tokens = tonumber(state[1])
                last_refill = tonumber(state[2])

                local elapsed = math.max(0, now - last_refill)

                tokens = math.min(
                    capacity,
                    tokens + (elapsed * refill_tokens / refill_period)
                )

                last_refill = now
            end

            local allowed = 0

            if tokens >= 1 then
                tokens = tokens - 1
                allowed = 1
            end
            
            redis.call('HSET', KEYS[1],
                'tokens', tostring(tokens),
                'last_refill', tostring(last_refill))

            redis.call('PEXPIRE', KEYS[1], timeout)

            return {allowed, tostring(tokens)}
            """;
    private final ReactiveStringRedisTemplate redisTemplate;
    private final RateLimitProperties rateLimitProperties;
    private final DefaultRedisScript<List> redisScript;

    public RateLimiterService(ReactiveStringRedisTemplate redisTemplate, RateLimitProperties rateLimitProperties) {
        this.redisTemplate = redisTemplate;
        this.rateLimitProperties = rateLimitProperties;

        this.redisScript = new DefaultRedisScript<>();
        this.redisScript.setScriptText(TOKEN_BUCKET_SCRIPT);
        this.redisScript.setResultType(List.class);
    }

    public Mono<RateLimitDecision> tryConsume(String identity, ResolvedRateLimitPolicy rateLimitPolicy) {
        String key = buildKey(rateLimitPolicy, identity);

        long refillPeriodsMillis = rateLimitPolicy.refillPeriod().toMillis();
        long refillCycles = (long) Math.ceil((double) rateLimitPolicy.capacity() / rateLimitPolicy.refillTokens());
        long fullRefillMillis = refillCycles * refillPeriodsMillis;
        long timeoutMillis = Math.max(rateLimitProperties.getTimeout().toMillis(), fullRefillMillis + 1_000);

        return redisTemplate.execute(redisScript,
                List.of(key),
                String.valueOf(rateLimitPolicy.capacity()),
                String.valueOf(rateLimitPolicy.refillTokens()),
                String.valueOf(refillPeriodsMillis),
                String.valueOf(timeoutMillis))
                .next()
                .map(result -> {
                    if (result == null || result.size() < 2) {
                        return RateLimitDecision.denied(0.0);
                    }
                    boolean allowed = ((Number) result.get(0)).longValue() == 1L;
                    double tokens = Double.parseDouble(String.valueOf(result.get(1)));
                    return new RateLimitDecision(allowed, tokens);
                })
                .defaultIfEmpty(RateLimitDecision.denied(0.0));
    }

    private String buildKey(ResolvedRateLimitPolicy rateLimitPolicy, String identity) {
        String encodedIdentity = Base64.getUrlEncoder().withoutPadding().encodeToString(identity.getBytes(UTF_8));
        return rateLimitProperties.getKeyPrefix() + rateLimitPolicy.id() + ":" + encodedIdentity;
    }
}
