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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.featureflag;

import java.util.Objects;
import java.util.Optional;

import org.springframework.http.HttpStatus;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.reactive.HandlerMapping;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.featureflag.FeatureFlagPort;
import dev.daymor.ultimanexus.jvm.application.contract.featureflag.FeatureGated;
import dev.daymor.ultimanexus.jvm.application.contract.featureflag.FlagContext;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.tenancy.reactive.TenantThreadLocalAccessor;

/**
 * Closes a gated reactive endpoint when its flag is off.
 *
 * <p>
 * The reactive peer of the servlet feature-flag interceptor, and it
 * exists because the code generator stamps the same {@link FeatureGated}
 * marker on a reactive controller: without this filter that marker would
 * be inert on WebFlux and a disabled capability would serve its data.
 * </p>
 *
 * <p>
 * Answers {@code 404 Not Found} rather than {@code 403 Forbidden}, for
 * the same reason the blocking gate does — a {@code 403} would confirm
 * that an unreleased endpoint exists to exactly the callers a dark launch
 * hides it from.
 * </p>
 *
 * <p>
 * The handler is resolved through the {@link HandlerMapping} rather than
 * matched against paths, so the gate reads the marker the generator
 * actually emitted. The lookup returns a {@code Mono} and is composed
 * into the chain rather than awaited, because blocking here would occupy
 * an event-loop thread. The tenant is read from the Reactor context, not
 * a thread-local: on this stack a request is not confined to the thread
 * that accepted it, so a thread-scoped lookup would evaluate against
 * whatever tenant that thread last served.
 * </p>
 *
 * {@snippet :
 *
 * WebFilter gate = new ReactiveFeatureFlagFilter(handlerMapping, featureFlags);
 * }
 *
 * @author Malcolm Rozé
 * @see    FeatureGated
 * @since  0.9.0
 */
public class ReactiveFeatureFlagFilter implements WebFilter {

    /** Resolves the handler a request would reach. */
    private final HandlerMapping handlerMapping;

    /** The evaluation backend. */
    private final FeatureFlagPort featureFlags;

    /**
     * Creates the reactive gate.
     *
     * @param handlerMapping resolves the handler a request would reach.
     * @param featureFlags   the evaluation backend.
     */
    public ReactiveFeatureFlagFilter(final HandlerMapping handlerMapping, final FeatureFlagPort featureFlags) {

        this.handlerMapping = Objects.requireNonNull(handlerMapping, "handlerMapping");
        this.featureFlags = Objects.requireNonNull(featureFlags, "featureFlags");
    }

    @Override
    public Mono<Void> filter(final ServerWebExchange exchange, final WebFilterChain chain) {

        return handlerMapping.getHandler(exchange)
            .map(ReactiveFeatureFlagFilter::markerOf)
            .flatMap(this::admits)
            .defaultIfEmpty(Boolean.TRUE)
            .flatMap(admitted -> proceed(admitted, exchange, chain));
    }

    private Mono<Boolean> admits(final Optional<FeatureGated> marker) {

        return marker.map(gated -> subjectFor(gated).map(subject -> isEnabled(gated, subject)))
            .orElseGet(() -> Mono.just(Boolean.TRUE));
    }

    private boolean isEnabled(final FeatureGated marker, final FlagContext subject) {

        return featureFlags.evaluate(marker.value(), subject).enabled();
    }

    private static
        Mono<Void> proceed(final Boolean admitted, final ServerWebExchange exchange, final WebFilterChain chain) {

        if (admitted) {

            return chain.filter(exchange);
        }
        exchange.getResponse().setStatusCode(HttpStatus.NOT_FOUND);
        return exchange.getResponse().setComplete();
    }

    private static Mono<FlagContext> subjectFor(final FeatureGated marker) {

        if (!marker.tenantAware()) {

            return Mono.just(FlagContext.EMPTY);
        }
        return Mono
            .deferContextual(context -> Mono.just(context.<String>getOrEmpty(TenantThreadLocalAccessor.CONTEXT_KEY)
                .map(FlagContext::forTenant)
                .orElse(FlagContext.EMPTY)));
    }

    private static Optional<FeatureGated> markerOf(final Object handler) {

        if (!(handler instanceof final HandlerMethod handlerMethod)) {

            return Optional.empty();
        }
        final FeatureGated onMethod = handlerMethod.getMethodAnnotation(FeatureGated.class);

        if (onMethod != null) {

            return Optional.of(onMethod);
        }
        return Optional.ofNullable(handlerMethod.getBeanType().getAnnotation(FeatureGated.class));
    }
}
