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

package dev.daymor.ultimanexus.jvm.configuration.spring.security;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.context.runner.ReactiveWebApplicationContextRunner;

import dev.daymor.ultimanexus.jvm.application.contract.event.ReactiveInboundPrincipalBinder;
import dev.daymor.ultimanexus.jvm.application.contract.security.SecurityContextAccessor;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.security.SpringSecurityContextAccessor;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.security.reactive.ReactiveSecurityContextAccessor;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.security.reactive.ReactiveSpringInboundPrincipalBinder;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ReactiveSecurityAutoConfig}.
 *
 * <p>
 * The assertion that matters is which accessor a reactive application ends up
 * with. Registering the thread-local one there is not a startup failure — it
 * simply reports that nobody is signed in, for every request — so only the bean
 * type distinguishes a working application from a silently anonymous one.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveSecurityAutoConfigTest {

    /**
     * Both accessor auto-configurations, the servlet one declared first.
     *
     * <p>
     * The order matters and is deliberately the unfavourable one: with
     * {@code @ConditionalOnMissingBean} on both beans, whichever is evaluated first
     * wins, and the framework's own imports file lists the servlet configuration
     * first. Declaring the reactive one first here would let these tests pass on
     * declaration order alone — proving nothing about a real application, where the
     * conditions are what must decide.
     * </p>
     */
    private static final AutoConfigurations BOTH
        = AutoConfigurations.of(SecurityAutoConfig.class, ReactiveSecurityAutoConfig.class);

    /** A reactive web application. */
    private final ReactiveWebApplicationContextRunner reactiveRunner
        = new ReactiveWebApplicationContextRunner().withConfiguration(BOTH);

    /** A non-web application, where neither web-scoped accessor applies. */
    private final ApplicationContextRunner plainRunner = new ApplicationContextRunner().withConfiguration(BOTH);

    @Test
    void shouldRegisterTheReactiveAccessorOnTheReactiveStack() {

        reactiveRunner.run(context -> assertThat(context).hasSingleBean(SecurityContextAccessor.class)
            .getBean(SecurityContextAccessor.class)
            .isInstanceOf(ReactiveSecurityContextAccessor.class));
    }

    // The thread-local accessor must not be what a reactive application gets, whichever order the
    // two auto-configurations happen to be evaluated in.
    @Test
    void shouldNotRegisterTheThreadLocalAccessorOnTheReactiveStack() {

        reactiveRunner.run(context -> assertThat(context.getBean(SecurityContextAccessor.class))
            .isNotInstanceOf(SpringSecurityContextAccessor.class));
    }

    @Test
    void shouldRegisterTheReactivePrincipalBinderOnTheReactiveStack() {

        reactiveRunner.run(context -> assertThat(context).hasSingleBean(ReactiveInboundPrincipalBinder.class)
            .getBean(ReactiveInboundPrincipalBinder.class)
            .isInstanceOf(ReactiveSpringInboundPrincipalBinder.class));
    }

    @Test
    void shouldNotRegisterTheReactivePrincipalBinderOffTheReactiveStack() {

        plainRunner.run(context -> assertThat(context).doesNotHaveBean(ReactiveInboundPrincipalBinder.class));
    }

    @Test
    void shouldLeaveTheNonReactiveStackWithTheThreadLocalAccessor() {

        plainRunner.run(context -> assertThat(context).getBean(SecurityContextAccessor.class)
            .isInstanceOf(SpringSecurityContextAccessor.class));
    }

    @Test
    void shouldEnableTheContextPropagationTheAccessorDependsOn() {

        reactiveRunner
            .run(context -> assertThat(ReactiveSecurityContextAccessor.hasAutomaticContextPropagation()).isTrue());
    }

    @Test
    void shouldBackOffWhenTheApplicationSuppliesItsOwnAccessor() {

        reactiveRunner.withUserConfiguration(SecurityAutoConfigTest.CustomAccessorConfig.class)
            .run(context -> assertThat(context).hasSingleBean(SecurityContextAccessor.class)
                .getBean(SecurityContextAccessor.class)
                .isNotInstanceOf(ReactiveSecurityContextAccessor.class));
    }

    @Test
    void shouldKeepTheAccessorWhateverTheHttpSwitchesSay() {

        reactiveRunner
            .withPropertyValues("ultima-nexus.security.filter-chain.mode=permit-all",
                "ultima-nexus.security.method-security.enabled=false")
            .run(context -> assertThat(context).hasSingleBean(SecurityContextAccessor.class)
                .getBean(SecurityContextAccessor.class)
                .isInstanceOf(ReactiveSecurityContextAccessor.class));
    }
}
