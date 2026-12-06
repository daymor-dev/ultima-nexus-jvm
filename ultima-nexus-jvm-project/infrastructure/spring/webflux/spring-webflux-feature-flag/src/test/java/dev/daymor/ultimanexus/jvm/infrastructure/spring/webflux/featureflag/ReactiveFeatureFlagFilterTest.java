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

import java.lang.reflect.Method;
import java.util.concurrent.atomic.AtomicBoolean;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.reactive.HandlerMapping;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.featureflag.FeatureFlagPort;
import dev.daymor.ultimanexus.jvm.application.contract.featureflag.FeatureGated;
import dev.daymor.ultimanexus.jvm.application.contract.featureflag.FlagContext;
import dev.daymor.ultimanexus.jvm.application.contract.featureflag.FlagDecision;
import dev.daymor.ultimanexus.jvm.application.contract.featureflag.FlagReason;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.tenancy.reactive.TenantThreadLocalAccessor;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ReactiveFeatureFlagFilter}.
 *
 * <p>
 * The gate exists to stop a disabled capability from serving, so each
 * case asserts the two observable outcomes that matter: whether the chain
 * was reached at all, and what status the response carries when it was
 * not.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveFeatureFlagFilterTest {

    /** The flag the gated handlers are bound to. */
    private static final String FLAG = "new-checkout";

    /** The tenant a confined rule admits. */
    private static final String TENANT = "acme";

    /** The request path handlers are resolved for. */
    private static final String PATH = "/api/orders";

    @Test
    void shouldReachTheChainWhenTheFlagIsOn() {

        final AtomicBoolean reached = new AtomicBoolean();

        filterWith(gatedHandler(), subject -> FlagDecision.on(FLAG), reached, null);

        assertThat(reached).isTrue();
    }

    @Test
    void shouldReportNotFoundWhenTheFlagIsOff() {

        final AtomicBoolean reached = new AtomicBoolean();

        final HttpStatusCode status = filterWith(gatedHandler(), subject -> disabled(), reached, null);

        assertThat(reached).isFalse();
        assertThat(status).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void shouldReachTheChainWhenTheHandlerCarriesNoMarker() {

        final AtomicBoolean reached = new AtomicBoolean();

        filterWith(ungatedHandler(), subject -> disabled(), reached, null);

        assertThat(reached).isTrue();
    }

    @Test
    void shouldReachTheChainWhenNoHandlerResolves() {

        final AtomicBoolean reached = new AtomicBoolean();

        filterWith(null, subject -> disabled(), reached, null);

        assertThat(reached).isTrue();
    }

    @Test
    void shouldEvaluateAgainstTheTenantOnTheReactorContext() {

        final AtomicBoolean reached = new AtomicBoolean();

        filterWith(gatedHandler(), ReactiveFeatureFlagFilterTest::decisionForTenant, reached, TENANT);

        assertThat(reached).isTrue();
    }

    @Test
    void shouldEvaluateTenantLessWhenTheContextCarriesNoTenant() {

        final AtomicBoolean reached = new AtomicBoolean();

        filterWith(gatedHandler(), ReactiveFeatureFlagFilterTest::decisionForTenant, reached, null);

        assertThat(reached).isFalse();
    }

    private static FlagDecision disabled() {

        return FlagDecision.off(FLAG, FlagReason.DISABLED);
    }

    private static FlagDecision decisionForTenant(final FlagContext subject) {

        if (TENANT.equals(subject.tenant())) {

            return FlagDecision.on(FLAG);
        }
        return FlagDecision.off(FLAG, FlagReason.TENANT_EXCLUDED);
    }

    private static @Nullable HttpStatusCode filterWith(
        final @Nullable Object handler, final Decider decider, final AtomicBoolean reached,
        final @Nullable String tenant) {

        final MockServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.get(PATH));
        final ReactiveFeatureFlagFilter filter = new ReactiveFeatureFlagFilter(mappingFor(handler), portOf(decider));

        Mono<Void> result = filter.filter(exchange, chainRecording(reached));

        if (tenant != null) {

            result = result.contextWrite(context -> context.put(TenantThreadLocalAccessor.CONTEXT_KEY, tenant));
        }
        result.block();
        return exchange.getResponse().getStatusCode();
    }

    private static HandlerMapping mappingFor(final @Nullable Object handler) {

        return exchange -> Mono.justOrEmpty(handler);
    }

    private static FeatureFlagPort portOf(final Decider decider) {

        return (flag, context) -> decider.decide(context);
    }

    private static WebFilterChain chainRecording(final AtomicBoolean reached) {

        return exchange -> {

            reached.set(true);
            return Mono.empty();
        };
    }

    private static HandlerMethod gatedHandler() {

        return handlerMethodOn(new GatedController());
    }

    private static HandlerMethod ungatedHandler() {

        return handlerMethodOn(new OpenController());
    }

    private static HandlerMethod handlerMethodOn(final Object bean) {

        try {

            final Method method = bean.getClass().getMethod("handle");
            return new HandlerMethod(bean, method);
        } catch (final NoSuchMethodException exception) {

            throw new IllegalStateException(exception);
        }
    }

    /** Chooses a decision from the subject the gate built. */
    @FunctionalInterface
    private interface Decider {

        /**
         * Decides the flag for the supplied subject.
         *
         * @param  subject the evaluation subject.
         * @return         the decision.
         */
        FlagDecision decide(FlagContext subject);
    }

    /** A controller carrying the marker the generator stamps. */
    @FeatureGated(FLAG)
    public static final class GatedController {

        /** Stands in for a generated endpoint. */
        public void handle() {

            // Reaching the chain is asserted through the recorder, never here
        }
    }

    /** A controller carrying no marker. */
    public static final class OpenController {

        /** Stands in for an ungated generated endpoint. */
        public void handle() {

            // Reaching the chain is asserted through the recorder, never here
        }
    }
}
