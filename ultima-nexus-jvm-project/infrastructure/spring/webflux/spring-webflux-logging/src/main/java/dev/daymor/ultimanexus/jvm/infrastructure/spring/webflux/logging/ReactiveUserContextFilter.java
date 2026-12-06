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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.logging;

import java.util.Optional;

import org.springframework.core.Ordered;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.security.Principal;
import dev.daymor.ultimanexus.jvm.application.contract.security.SecurityContextAccessor;

/**
 * Binds the authenticated principal's name into the Reactor context for the
 * whole reactive request, so every log record emitted while a user is acting
 * carries their identity.
 *
 * <p>
 * The reactive peer of the servlet {@code MdcUserContextFilter}. The servlet
 * one binds the principal into the MDC for the duration of a request thread;
 * a reactive request has no such thread, so the value goes into the Reactor
 * context instead and {@link UserContextThreadLocalAccessor} mirrors it into
 * the MDC around each scheduler hop.
 * </p>
 *
 * <p>
 * The principal is read through the vendor-neutral
 * {@link SecurityContextAccessor} — the filter never imports Spring Security
 * directly — and an anonymous request binds nothing, so a public endpoint
 * produces log records with no {@code user.name} key rather than an empty
 * one.
 * </p>
 *
 * {@snippet :
 *
 * @Bean
 * ReactiveUserContextFilter userContextFilter(final SecurityContextAccessor accessor) {
 *
 *     return new ReactiveUserContextFilter(accessor);
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    UserContextThreadLocalAccessor
 * @see    ReactiveCorrelationIdFilter
 * @since  0.9.0
 */
public final class ReactiveUserContextFilter implements WebFilter, Ordered {

    /**
     * Runs just after the correlation-id filter, so a log record carries the
     * request id whether or not a principal was resolved.
     */
    private static final int ORDER = HIGHEST_PRECEDENCE + 1;

    /** The vendor-neutral accessor the principal is read through. */
    private final SecurityContextAccessor securityContextAccessor;

    /**
     * Creates the filter over the accessor exposing the current principal.
     *
     * @param securityContextAccessor the accessor the principal is read
     *                                through.
     */
    public ReactiveUserContextFilter(final SecurityContextAccessor securityContextAccessor) {

        this.securityContextAccessor = securityContextAccessor;
    }

    @Override
    public int getOrder() {

        return ORDER;
    }

    @Override
    public Mono<Void> filter(final ServerWebExchange exchange, final WebFilterChain chain) {

        final Optional<Principal> principal = securityContextAccessor.currentPrincipal();

        if (principal.isEmpty()) {

            return chain.filter(exchange);
        }
        final String name = principal.get().name();
        return chain.filter(exchange)
            .contextWrite(context -> context.put(UserContextThreadLocalAccessor.CONTEXT_KEY, name));
    }
}
