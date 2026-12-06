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

package dev.daymor.ultimanexus.jvm.configuration.spring.webflux.logging;

import java.util.Optional;
import java.util.Set;

import io.micrometer.context.ContextRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.context.runner.ReactiveWebApplicationContextRunner;

import dev.daymor.ultimanexus.jvm.application.contract.security.Principal;
import dev.daymor.ultimanexus.jvm.application.contract.security.SecurityContextAccessor;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.logging.CorrelationIdThreadLocalAccessor;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.logging.ReactiveCorrelationIdFilter;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.logging.ReactiveUserContextFilter;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.logging.UserContextThreadLocalAccessor;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ReactiveCorrelationIdAutoConfig}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveCorrelationIdAutoConfigTest {

    /** The property that turns the framework's logging wiring off. */
    private static final String DISABLED = "ultima-nexus.logging.enabled=false";

    /** A reactive web context — the only stack this configuration applies to. */
    private final ReactiveWebApplicationContextRunner reactiveRunner = new ReactiveWebApplicationContextRunner()
        .withConfiguration(AutoConfigurations.of(ReactiveCorrelationIdAutoConfig.class));

    @Test
    void shouldRegisterTheFilterOnTheReactiveStack() {

        reactiveRunner.run(context -> assertThat(context).hasSingleBean(ReactiveCorrelationIdFilter.class));
    }

    @Test
    void shouldTeachReactorToMoveTheIdBetweenTheContextAndTheMdc() {

        // The filter alone is not enough: without a registered accessor, the id would sit on the
        // Reactor context and never reach a thread-scoped logging call.
        reactiveRunner.run(context -> assertThat(ContextRegistry.getInstance().getThreadLocalAccessors()).anySatisfy(
            accessor -> assertThat(accessor.key()).isEqualTo(CorrelationIdThreadLocalAccessor.CONTEXT_KEY)));
    }

    @Test
    void shouldBackOffWhenTheApplicationTurnsLoggingOff() {

        reactiveRunner.withPropertyValues(DISABLED)
            .run(context -> assertThat(context).doesNotHaveBean(ReactiveCorrelationIdFilter.class));
    }

    @Test
    void shouldBackOffEntirelyWhenTheStackIsNotReactive() {

        // A servlet application binds its request id on a thread-local instead, so this filter must
        // not appear there.
        new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(ReactiveCorrelationIdAutoConfig.class))
            .run(context -> assertThat(context).doesNotHaveBean(ReactiveCorrelationIdFilter.class));
    }

    @Test
    void shouldRegisterTheUserContextFilterWhenAnAccessorIsPresent() {

        reactiveRunner.withBean(SecurityContextAccessor.class, AccessorStub::new)
            .run(context -> assertThat(context).hasSingleBean(ReactiveUserContextFilter.class));
    }

    @Test
    void shouldTeachReactorToMoveThePrincipalBetweenTheContextAndTheMdc() {

        // Same reason as the request id: without a registered accessor the principal would sit on
        // the Reactor context and never reach a thread-scoped logging call.
        reactiveRunner.withBean(SecurityContextAccessor.class, AccessorStub::new)
            .run(context -> assertThat(ContextRegistry.getInstance().getThreadLocalAccessors()).anySatisfy(
                accessor -> assertThat(accessor.key()).isEqualTo(UserContextThreadLocalAccessor.CONTEXT_KEY)));
    }

    @Test
    void shouldBackOffTheUserContextFilterWhenNoAccessorIsPresent() {

        // An application with no security wiring exposes no principal, so binding one would be a
        // bean that could never resolve anything.
        reactiveRunner.run(context -> assertThat(context).doesNotHaveBean(ReactiveUserContextFilter.class));
    }

    /** Minimal accessor standing in for an application's security wiring. */
    private static final class AccessorStub implements SecurityContextAccessor {

        @Override
        public Optional<Principal> currentPrincipal() {

            return Optional.empty();
        }

        @Override
        public boolean hasRole(final String role) {

            return false;
        }

        @Override
        public Set<String> currentRoles() {

            return Set.of();
        }
    }
}
