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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.tenancy.reactive;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;

import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpHeaders;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantIdentifierResolver;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantResolutionSource;

/**
 * Binds the resolved tenant into the Reactor context for the whole
 * reactive request.
 *
 * <p>
 * The reactive peer of the servlet tenant filter. It resolves the tenant
 * once at the edge through the same neutral
 * {@link TenantIdentifierResolver} the blocking stack uses, then writes
 * it into the Reactor context rather than a thread-local — because on a
 * reactive stack the request is not confined to the thread that accepted
 * it, so only the context reliably follows the request across operators
 * and schedulers.
 * </p>
 *
 * <p>
 * Nothing is bound when no tenant resolves, so a rule confined to named
 * tenants evaluates closed downstream instead of silently matching
 * whatever tenant a pooled thread last served.
 * </p>
 *
 * <p>
 * The resolver reads the request only; a tenant taken from the caller's
 * token is bound by {@link ReactiveClaimTenantFilter}, which runs after
 * authentication.
 * </p>
 *
 * <p>
 * Every request header the resolver reads is named in the reply's
 * {@code Vary} header, whether the request carried it or not: the tenant
 * it carries changes the reply, and a cache that keys a reply by its URL
 * alone would otherwise serve one tenant's reply to a request for another
 * (RFC 9110, section 12.5.5).
 * </p>
 *
 * {@snippet :
 *
 * WebFilter filter = new ReactiveTenantFilter(tenantIdentifierResolver);
 * }
 *
 * @author Malcolm Rozé
 * @see    TenantThreadLocalAccessor
 * @since  0.9.0
 */
public class ReactiveTenantFilter implements WebFilter {

    /** Extracts the tenant identifier from the request. */
    private final TenantIdentifierResolver resolver;

    /**
     * Creates a filter over the application's tenant resolver.
     *
     * @param resolver the tenant-identifier resolver.
     */
    public ReactiveTenantFilter(final TenantIdentifierResolver resolver) {

        this.resolver = resolver;
    }

    @Override
    public Mono<Void> filter(final ServerWebExchange exchange, final WebFilterChain chain) {

        final ExchangeResolutionSource source = new ExchangeResolutionSource(exchange);
        final Optional<String> tenant = resolver.resolve(source);
        source.headersRead().forEach(name -> exchange.getResponse().getHeaders().add(HttpHeaders.VARY, name));

        if (tenant.isEmpty()) {

            return chain.filter(exchange);
        }
        return chain.filter(exchange)
            .contextWrite(context -> context.put(TenantThreadLocalAccessor.CONTEXT_KEY, tenant.get()));
    }

    /**
     * Adapts a reactive exchange to the neutral resolution source.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    private static final class ExchangeResolutionSource implements TenantResolutionSource {

        /** The exchange headers are read from. */
        private final ServerWebExchange exchange;

        /** The names of the headers read so far, in reading order. */
        private final Set<String> readHeaderNames = new LinkedHashSet<>();

        private ExchangeResolutionSource(final ServerWebExchange exchange) {

            this.exchange = exchange;
        }

        @Override
        public @Nullable String header(final String name) {

            readHeaderNames.add(name);
            return exchange.getRequest().getHeaders().getFirst(name);
        }

        private Set<String> headersRead() {

            return Collections.unmodifiableSet(readHeaderNames);
        }
    }
}
