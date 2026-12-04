package com.devansh.gateway.config;

import java.net.InetSocketAddress;
import java.util.Optional;

import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

import reactor.core.publisher.Mono;

/**
 * Keys for the Redis token-bucket rate limiters configured on the routes in
 * application.properties (RequestRateLimiter filters).
 */
@Configuration
public class RateLimitConfig {

    /**
     * Per user, for authenticated routes. JwtAuthenticationFilter runs
     * before route filters and replaces X-User-Id with the id from the
     * verified token, so the key cannot be spoofed. An empty key (no user)
     * is denied.
     */
    @Bean
    @Primary
    public KeyResolver userKeyResolver() {
        return exchange -> Mono.justOrEmpty(
                exchange.getRequest().getHeaders().getFirst("X-User-Id"));
    }

    /**
     * Per client IP, for login and registration, which have no user yet.
     * Behind a reverse proxy this sees the proxy's address until forwarded
     * headers are trusted (server.forward-headers-strategy, Phase 3).
     */
    @Bean
    public KeyResolver ipKeyResolver() {
        return exchange -> Mono.justOrEmpty(
                Optional.ofNullable(exchange.getRequest().getRemoteAddress())
                        .map(InetSocketAddress::getAddress)
                        .map(address -> address.getHostAddress()));
    }
}
