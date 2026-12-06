/*
 * Copyright (C) 2025 daymor.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.ratelimit;

import java.security.Principal;
import java.util.Locale;
import java.util.Objects;

import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.ClientAddresses;

/**
 * Resolves a client key the same four ways the servlet resolver does.
 *
 * <p>
 * USER keys on the authenticated principal, API_KEY and TENANT on a configured
 * header, IP on the caller's address. Each falls back to the address when what
 * it asked for is absent, so a policy always has something to count against —
 * a resolver that returned nothing would silently exempt the request it could
 * not identify, which is the opposite of what a limit is for.
 * </p>
 *
 * <p>
 * The caller's address is decided by {@link ClientAddresses}, the rule the
 * servlet stack applies too: the socket peer, unless the peer is a configured
 * trusted proxy, in which case the rightmost {@code X-Forwarded-For} hop that
 * is not itself a trusted proxy. {@code X-Forwarded-For} is caller-supplied, so
 * believing it from anyone else would let one caller present a fresh address on
 * every attempt and escape every per-address limit.
 * </p>
 *
 * {@snippet :
 * final ReactiveRateLimitKeyResolver resolver
 *     = new DefaultReactiveRateLimitKeyResolver("X-API-Key", "X-Tenant-ID", new ClientAddresses(Set.of("10.0.0.1")));
 *
 * resolver.resolve(exchange, "USER").subscribe(key -> log.debug("counting {}", key));
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveRateLimitKeyResolver
 * @since  0.9.0
 */
public class DefaultReactiveRateLimitKeyResolver implements ReactiveRateLimitKeyResolver {

    /** Keys on the authenticated principal. */
    private static final String USER = "USER";

    /** Keys on the configured API-key header. */
    private static final String API_KEY = "API_KEY";

    /** Keys on the configured tenant header. */
    private static final String TENANT = "TENANT";

    /** The header carrying the API key. */
    private final String apiKeyHeader;

    /** The header carrying the tenant identifier. */
    private final String tenantHeader;

    /** Decides the caller's address from the peer and the trusted proxies. */
    private final ClientAddresses clientAddresses;

    /**
     * Creates the resolver.
     *
     * @param apiKeyHeaderName The header carrying the API key (e.g. {@code X-API-Key}).
     * @param tenantHeaderName The header carrying the tenant identifier (e.g. {@code X-Tenant-ID}).
     * @param addresses        Decides the caller's address from the peer and the trusted proxies.
     */
    public DefaultReactiveRateLimitKeyResolver(
        final String apiKeyHeaderName, final String tenantHeaderName, final ClientAddresses addresses) {

        this.apiKeyHeader = Objects.requireNonNull(apiKeyHeaderName, "apiKeyHeaderName");
        this.tenantHeader = Objects.requireNonNull(tenantHeaderName, "tenantHeaderName");
        this.clientAddresses = Objects.requireNonNull(addresses, "addresses");
    }

    @Override
    public Mono<String> resolve(final ServerWebExchange exchange, final String keyBy) {

        final ServerHttpRequest request = exchange.getRequest();

        return switch (keyBy.strip().toUpperCase(Locale.ROOT)) {

            case USER -> resolveUser(exchange);
            case API_KEY -> Mono.just(headerOrClientIp(request, apiKeyHeader));
            case TENANT -> Mono.just(headerOrClientIp(request, tenantHeader));
            default -> Mono.just(clientIp(request));
        };
    }

    /**
     * The principal's name, or the caller's address when nobody is authenticated.
     *
     * <p>
     * The principal is read from the exchange rather than from a thread local:
     * on WebFlux the security context lives in the Reactor context, and a
     * {@code SecurityContextHolder} lookup here would find nothing.
     * </p>
     *
     * @param  exchange The current exchange.
     * @return          The key.
     */
    private Mono<String> resolveUser(final ServerWebExchange exchange) {

        return exchange.<Principal>getPrincipal()
            .map(Principal::getName)
            .filter(name -> !name.isBlank())
            .defaultIfEmpty(clientIp(exchange.getRequest()));
    }

    /**
     * The named header's value, or the caller's address when it is absent.
     *
     * @param  request The current request.
     * @param  header  The header to read.
     * @return         The key.
     */
    private String headerOrClientIp(final ServerHttpRequest request, final String header) {

        final String value = request.getHeaders().getFirst(header);

        if (value != null && !value.isBlank()) {

            return value.strip();
        }
        return clientIp(request);
    }

    /**
     * The caller's address, under the trusted-proxy rule.
     *
     * @param  request The current request.
     * @return         The address.
     */
    private String clientIp(final ServerHttpRequest request) {

        return clientAddresses.resolve(PeerAddresses.of(request),
            request.getHeaders().getFirst(ClientAddresses.X_FORWARDED_FOR));
    }
}
