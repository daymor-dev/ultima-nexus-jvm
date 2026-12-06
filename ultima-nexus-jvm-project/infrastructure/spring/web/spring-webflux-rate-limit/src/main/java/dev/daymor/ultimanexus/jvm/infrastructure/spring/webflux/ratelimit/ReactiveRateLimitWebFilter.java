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

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.jspecify.annotations.Nullable;
import org.springframework.core.Ordered;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.reactive.HandlerMapping;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.BucketProvider;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.RateLimitPolicy;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.RateLimitPolicyResolver;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.RateLimitProblemBody;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.RateLimitThrottle;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.RateLimited;

/**
 * Enforces {@code @RateLimited} on the reactive stack.
 *
 * <p>
 * The peer of the Spring MVC {@code RateLimitInterceptor}, and the reason this
 * module exists: WebFlux runs no {@code HandlerInterceptor} chain, so on a
 * reactive application the marker was accepted and enforced by nothing. An
 * endpoint that reads as limited and is not is worse than one with no
 * annotation, because the declaration stops anyone looking.
 * </p>
 *
 * <p>
 * A {@link WebFilter} runs before the request is mapped to a handler, so the
 * handler is resolved here through {@link HandlerMapping#getHandler} rather
 * than received as an argument. That resolution is itself reactive and is
 * composed into the chain instead of being awaited — blocking an event-loop
 * thread to decide whether to rate-limit would cost more than the limit saves.
 * The mappings are consulted in order and the first match wins, which is the
 * order the dispatcher itself uses.
 * </p>
 *
 * <p>
 * The refusal is byte-identical to the servlet one — same status, same
 * {@code Retry-After}, same IETF {@code RateLimit-*} headers, same RFC 9457
 * body from {@link RateLimitProblemBody} — because a caller must not be able to
 * tell which stack refused it.
 * </p>
 *
 * <p>
 * Under a {@code THROTTLE} policy an exhausted caller is delayed until its
 * token refills, within the {@link RateLimitThrottle} cap, and then served. The
 * delay is a timer, not a parked thread, so waiting callers cost the event loop
 * nothing.
 * </p>
 *
 * {@snippet :
 *
 * @Bean
 * ReactiveRateLimitWebFilter rateLimitWebFilter(
 *     final BucketProvider buckets, final ReactiveRateLimitKeyResolver keys,
 *     final ObjectProvider<HandlerMapping> mappings, final RateLimitThrottle throttle) {
 *
 *     return new ReactiveRateLimitWebFilter(buckets, keys, mappings.orderedStream().toList(), throttle);
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveRateLimitKeyResolver
 * @since  0.9.0
 */
public class ReactiveRateLimitWebFilter implements WebFilter, Ordered {

    /** Header a caller names its tier in. */
    private static final String TIER_HEADER = "X-RateLimit-Tier";

    /** How far ahead of the lowest precedence the filter runs. */
    private static final int ORDER_MARGIN = 10;

    /**
     * Runs after security so that a USER key can see the authenticated
     * principal, and before the handler so an exhausted caller never reaches it.
     */
    private static final int FILTER_ORDER = LOWEST_PRECEDENCE - ORDER_MARGIN;

    /** The bucket backend. */
    private final BucketProvider buckets;

    /** Resolves the key a request counts against. */
    private final ReactiveRateLimitKeyResolver keys;

    /** The mappings consulted to find the handler of a request. */
    private final List<HandlerMapping> mappings;

    /** Caps how long a throttled request waits for its token. */
    private final RateLimitThrottle throttle;

    /**
     * Creates the filter.
     *
     * @param bucketProvider  The bucket backend.
     * @param keyResolver     Resolves the key a request counts against.
     * @param handlerMappings The mappings consulted to find a request's handler, in dispatcher order.
     * @param throttleCap     Caps how long a throttled request waits for its token.
     */
    public ReactiveRateLimitWebFilter(
        final BucketProvider bucketProvider, final ReactiveRateLimitKeyResolver keyResolver,
        final List<HandlerMapping> handlerMappings, final RateLimitThrottle throttleCap) {

        this.buckets = Objects.requireNonNull(bucketProvider, "bucketProvider");
        this.keys = Objects.requireNonNull(keyResolver, "keyResolver");
        this.mappings = List.copyOf(Objects.requireNonNull(handlerMappings, "handlerMappings"));
        this.throttle = Objects.requireNonNull(throttleCap, "throttleCap");
    }

    @Override
    public int getOrder() {

        return FILTER_ORDER;
    }

    @Override
    public Mono<Void> filter(final ServerWebExchange exchange, final WebFilterChain chain) {

        // The handler lookup is mapped to a decision BEFORE the work is run: a Mono<Void> completes empty
        // whether it passed the request on or refused it, so composing switchIfEmpty over the enforcement
        // itself would run the chain a second time on success and run it anyway after a refusal.
        return handlerOf(exchange).map(Optional::of)
            .defaultIfEmpty(Optional.empty())
            .flatMap(handler -> handler.map(found -> enforceIfLimited(exchange, chain, found))
                .orElseGet(() -> chain.filter(exchange)));
    }

    /**
     * The handler method a request maps to, or empty when it maps to none.
     *
     * <p>
     * Only a {@link HandlerMethod} can carry the marker, so anything else — a
     * functional route, a static resource — is passed through rather than
     * examined.
     * </p>
     *
     * @param  exchange The current exchange.
     * @return          The handler method, or empty.
     */
    private Mono<HandlerMethod> handlerOf(final ServerWebExchange exchange) {

        return Mono.defer(() -> firstMatch(exchange, 0));
    }

    /**
     * The first mapping that claims the request, consulted in order.
     *
     * <p>
     * Recursive rather than a {@code concat} over the list because a mapping
     * that does not match completes empty, and the search has to stop at the
     * first one that does — which is the order the dispatcher resolves in.
     * </p>
     *
     * @param  exchange The current exchange.
     * @param  index    Which mapping to consult.
     * @return          The handler method, or empty.
     */
    private Mono<HandlerMethod> firstMatch(final ServerWebExchange exchange, final int index) {

        if (index >= mappings.size()) {

            return Mono.empty();
        }

        return mappings.get(index)
            .getHandler(exchange)
            .filter(HandlerMethod.class::isInstance)
            .cast(HandlerMethod.class)
            .switchIfEmpty(Mono.defer(() -> firstMatch(exchange, index + 1)))
            // A mapping that fails to resolve must not fail the request: the dispatcher will raise the
            // same problem itself, with the response shape it owns.
            .onErrorResume(cause -> firstMatch(exchange, index + 1));
    }

    /**
     * Enforces the policy the handler declares, or passes the request through.
     *
     * @param  exchange The current exchange.
     * @param  chain    The rest of the chain.
     * @param  handler  The resolved handler.
     * @return          The completed exchange.
     */
    private Mono<Void> enforceIfLimited(
        final ServerWebExchange exchange, final WebFilterChain chain, final HandlerMethod handler) {

        final RateLimited marker = markerOf(handler);

        if (marker == null) {

            return chain.filter(exchange);
        }
        final RateLimitPolicy policy
            = RateLimitPolicyResolver.resolve(marker, exchange.getRequest().getHeaders().getFirst(TIER_HEADER));

        if (policy == null) {

            return chain.filter(exchange);
        }

        return keys.resolve(exchange, marker.keyBy()).flatMap(key -> consume(exchange, chain, handler, policy, key));
    }

    /**
     * Consumes a token — waiting for it when the policy throttles — and either
     * continues the chain or refuses.
     *
     * @param  exchange  The current exchange.
     * @param  chain     The rest of the chain.
     * @param  handler   The resolved handler.
     * @param  policy    The policy in force.
     * @param  clientKey The key this request counts against.
     * @return           The completed exchange.
     */
    private Mono<Void> consume(
        final ServerWebExchange exchange, final WebFilterChain chain, final HandlerMethod handler,
        final RateLimitPolicy policy, final String clientKey) {

        return ReactiveTokenSpender.spend(buckets, bucketKey(handler, clientKey), policy, throttle).flatMap(verdict -> {

            final ServerHttpResponse response = exchange.getResponse();
            ReactiveRateLimitResponses.writeHeaders(response, verdict);

            if (verdict.allowed()) {

                return chain.filter(exchange);
            }

            return ReactiveRateLimitResponses.refuse(response, verdict);
        });
    }

    /**
     * The marker on the method, or on the class when the method has none.
     *
     * @param  handler The resolved handler.
     * @return         The marker, or {@code null}.
     */
    private static @Nullable RateLimited markerOf(final HandlerMethod handler) {

        final RateLimited methodLevel = handler.getMethodAnnotation(RateLimited.class);

        if (methodLevel != null) {

            return methodLevel;
        }
        return handler.getBeanType().getAnnotation(RateLimited.class);
    }

    /**
     * The bucket a request counts against, scoped to the endpoint.
     *
     * <p>
     * Scoped per handler method rather than per client alone, matching the
     * servlet stack: one exhausted endpoint must not refuse every other one the
     * same caller uses.
     * </p>
     *
     * @param  handler   The resolved handler.
     * @param  clientKey The caller's key.
     * @return           The bucket key.
     */
    private static String bucketKey(final HandlerMethod handler, final String clientKey) {

        return handler.getBeanType().getName() + '#' + handler.getMethod().getName() + ':' + clientKey;
    }
}
