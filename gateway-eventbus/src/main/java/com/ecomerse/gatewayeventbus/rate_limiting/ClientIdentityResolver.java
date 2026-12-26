package com.ecomerse.gatewayeventbus.rate_limiting;

import com.ecomerse.gatewayeventbus.rate_limiting.config.RateLimitProperties;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.net.InetSocketAddress;
import java.util.Arrays;
import java.util.List;

@Component
public class ClientIdentityResolver {
    private static final String X_FORWARDED_FOR = "X-Forwarded-For";
    private final RateLimitProperties properties;

    public ClientIdentityResolver(RateLimitProperties properties) {
        this.properties = properties;
    }

    /**
     * Identity seam. For authenticated routes, prefer the user ID; otherwise
     * fall back to client IP. Change this method — not the limiter — to alter
     * identity granularity.
     */
    public Mono<String> resolve(ServerWebExchange exchange) {
        return exchange.getPrincipal()
                .ofType(JwtAuthenticationToken.class)
                .map(token -> "user:" + token.getToken().getSubject())
                .switchIfEmpty(Mono.fromSupplier(
                        () -> "ip:" + resolveClientIp(exchange.getRequest())));
    }


    private String resolveClientIp(ServerHttpRequest request) {
        if (properties.isTrustForwardedHeaders()) {
            List<String> chain = request.getHeaders().getOrEmpty(X_FORWARDED_FOR).stream()
                    .flatMap(value -> Arrays.stream(value.split(",")))
                    .map(String::trim)
                    .filter(value -> !value.isEmpty())
                    .toList();

            int hops = properties.getTrustedProxyHops();
            if (hops > 0 && chain.size() >= hops) {
                return chain.get(chain.size() - hops);
            }
        }

        InetSocketAddress remote = request.getRemoteAddress();
        if (remote == null || remote.getAddress() == null) {
            throw new IllegalStateException(
                    "Cannot determine client IP: no forwarded header and no remote address.");
        }
        return remote.getAddress().getHostAddress();
    }
}