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

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.context.runner.ReactiveWebApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.core.context.SecurityContextHolder;
import reactor.core.publisher.Mono;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link MethodSecurityAutoConfig} and
 * {@link ReactiveMethodSecurityAutoConfig}.
 *
 * <p>
 * Registering the infrastructure is not the claim; evaluating an
 * expression is. Each stack is therefore driven through a guarded method
 * with a caller the expression rejects and one it admits — an interceptor
 * that is registered but never consulted would pass a bean-presence
 * assertion and still leave every generated {@code @PreAuthorize} inert.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class MethodSecurityAutoConfigTest {

    /** Property switching method security off. */
    private static final String METHOD_SECURITY_OFF = "ultima-nexus.security.method-security.enabled=false";

    /** A role no guarded expression accepts. */
    private static final String USER_ROLE = "ROLE_USER";

    /** Both method-security auto-configurations, as the imports file lists them. */
    private static final AutoConfigurations BOTH
        = AutoConfigurations.of(MethodSecurityAutoConfig.class, ReactiveMethodSecurityAutoConfig.class);

    /** The bean Spring Security registers for {@code @PreAuthorize}. */
    private static final String PRE_AUTHORIZE = "preAuthorizeAuthorizationMethodInterceptor";

    /** The role the guarded operations require. */
    private static final String ADMIN = "ROLE_ADMIN";

    /** The value a guarded operation answers with. */
    private static final String APPROVED = "approved";

    /** A blocking (non-reactive) application. */
    private final ApplicationContextRunner blockingRunner
        = new ApplicationContextRunner().withConfiguration(BOTH).withUserConfiguration(GuardedOperations.class);

    /** A reactive web application. */
    private final ReactiveWebApplicationContextRunner reactiveRunner
        = new ReactiveWebApplicationContextRunner().withConfiguration(BOTH)
            .withUserConfiguration(GuardedOperations.class);

    @AfterEach
    void clearSecurityContext() {

        SecurityContextHolder.clearContext();
    }

    @Test
    void shouldRegisterTheBlockingInterceptorOnBlockingApplication() {

        blockingRunner.run(context -> assertThat(context).hasBean(PRE_AUTHORIZE));
    }

    @Test
    void shouldRegisterTheReactiveInterceptorOnReactiveApplication() {

        reactiveRunner.run(context -> assertThat(context).hasBean(PRE_AUTHORIZE));
    }

    @Test
    void shouldDenyBlockingCallerTheExpressionRejects() {

        SecurityContextHolder.getContext().setAuthentication(caller(USER_ROLE));

        blockingRunner.run(context -> assertThatThrownBy(() -> context.getBean(BlockingOperation.class).approve())
            .isInstanceOf(AccessDeniedException.class));
    }

    @Test
    void shouldAdmitBlockingCallerTheExpressionAccepts() {

        SecurityContextHolder.getContext().setAuthentication(caller(ADMIN));

        blockingRunner
            .run(context -> assertThat(context.getBean(BlockingOperation.class).approve()).isEqualTo(APPROVED));
    }

    @Test
    void shouldDenyReactiveCallerTheExpressionRejects() {

        reactiveRunner.run(context -> assertThatThrownBy(() -> context.getBean(ReactiveOperation.class)
            .approve()
            .contextWrite(ReactiveSecurityContextHolder.withAuthentication(caller(USER_ROLE)))
            .block()).isInstanceOf(AccessDeniedException.class));
    }

    @Test
    void shouldAdmitReactiveCallerTheExpressionAccepts() {

        reactiveRunner.run(context -> assertThat(context.getBean(ReactiveOperation.class)
            .approve()
            .contextWrite(ReactiveSecurityContextHolder.withAuthentication(caller(ADMIN)))
            .block()).isEqualTo(APPROVED));
    }

    @Test
    void shouldBackOffWhenTheApplicationEnablesMethodSecurityItself() {

        blockingRunner.withUserConfiguration(OwnMethodSecurity.class)
            .run(context -> assertThat(context).hasNotFailed()
                .hasBean(PRE_AUTHORIZE)
                .hasBean("securedAuthorizationMethodInterceptor"));
    }

    @Test
    void shouldStandDownWhenMethodSecurityIsSwitchedOff() {

        blockingRunner.withPropertyValues(METHOD_SECURITY_OFF)
            .run(context -> assertThat(context).doesNotHaveBean(PRE_AUTHORIZE));
    }

    @Test
    void shouldStandDownReactiveMethodSecurityWhenSwitchedOff() {

        reactiveRunner.withPropertyValues(METHOD_SECURITY_OFF)
            .run(context -> assertThat(context).doesNotHaveBean(PRE_AUTHORIZE));
    }

    private static Authentication caller(final String authority) {

        return new TestingAuthenticationToken("alice", "n/a", authority);
    }

    /** A blocking operation guarded by an expression. */
    interface BlockingOperation {

        /**
         * Approves something only an administrator may approve.
         *
         * @return the approval.
         */
        @PreAuthorize("hasRole('ADMIN')")
        String approve();
    }

    /** A reactive operation guarded by an expression. */
    interface ReactiveOperation {

        /**
         * Approves something only an administrator may approve.
         *
         * @return the approval, once subscribed.
         */
        @PreAuthorize("hasRole('ADMIN')")
        Mono<String> approve();
    }

    /**
     * The guarded operations, registered as beans so method security can
     * proxy them.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    @Configuration(proxyBeanMethods = false)
    static class GuardedOperations {

        /**
         * Registers the blocking operation.
         *
         * @return the operation.
         */
        @Bean
        BlockingOperation blockingOperation() {

            return () -> APPROVED;
        }

        /**
         * Registers the reactive operation.
         *
         * @return the operation.
         */
        @Bean
        ReactiveOperation reactiveOperation() {

            return () -> Mono.just(APPROVED);
        }
    }

    /**
     * An application enabling method security itself, with an attribute
     * the framework's configuration does not set.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    @Configuration(proxyBeanMethods = false)
    @EnableMethodSecurity(securedEnabled = true)
    static class OwnMethodSecurity {

        // Configuration is carried entirely by the annotation.
    }
}
