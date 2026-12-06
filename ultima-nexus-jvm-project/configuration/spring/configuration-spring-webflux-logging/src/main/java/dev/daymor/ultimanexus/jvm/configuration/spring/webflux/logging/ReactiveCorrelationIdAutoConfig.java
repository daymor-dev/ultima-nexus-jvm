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

import io.micrometer.context.ContextRegistry;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import reactor.core.publisher.Hooks;

import dev.daymor.ultimanexus.jvm.application.contract.security.SecurityContextAccessor;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.logging.CorrelationIdThreadLocalAccessor;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.logging.ReactiveCorrelationIdFilter;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.logging.ReactiveUserContextFilter;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.logging.UserContextThreadLocalAccessor;

/**
 * Spring Boot auto-configuration that gives a reactive application the same
 * per-request correlation id a servlet one gets, despite having no request
 * thread to pin it to.
 *
 * <p>
 * Three things have to be true for an ordinary {@code log.info(...)} call in a
 * reactive handler to carry the request id, and this configuration establishes
 * all three: the {@link ReactiveCorrelationIdFilter} puts the id on the Reactor
 * context (the only carrier that follows a request across threads);
 * registering {@link CorrelationIdThreadLocalAccessor} on the
 * {@link ContextRegistry} teaches Reactor how to move it between that context
 * and SLF4J's thread-scoped MDC; and
 * {@link Hooks#enableAutomaticContextPropagation()} makes it do so around every
 * operator, rather than only where a {@code contextCapture()} was written by
 * hand.
 * </p>
 *
 * <p>
 * The two global registrations are idempotent, so a context restart re-applies
 * them harmlessly.
 * </p>
 *
 * {@snippet :
 * # application.properties
 * # ultima-nexus.logging.enabled = true   (default)
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveCorrelationIdFilter
 * @see    CorrelationIdThreadLocalAccessor
 * @since  0.9.0
 */
@AutoConfiguration
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.REACTIVE)
@ConditionalOnClass(ReactiveCorrelationIdFilter.class)
@ConditionalOnProperty(prefix = "ultima-nexus.logging", name = "enabled", matchIfMissing = true)
public class ReactiveCorrelationIdAutoConfig {

    /**
     * Registers the reactive correlation-id filter, and the machinery that
     * makes the id it binds visible to thread-scoped logging.
     *
     * @return the configured reactive filter.
     */
    @Bean
    @ConditionalOnMissingBean
    public ReactiveCorrelationIdFilter ultimaNexusReactiveCorrelationIdFilter() {

        ContextRegistry.getInstance().registerThreadLocalAccessor(new CorrelationIdThreadLocalAccessor());
        Hooks.enableAutomaticContextPropagation();
        return new ReactiveCorrelationIdFilter();
    }

    /**
     * Registers the reactive user-context filter, the peer of the servlet
     * {@code MdcUserContextFilter}, so a reactive application's log records
     * carry the acting principal too.
     *
     * <p>
     * Micrometer Tracing supplies {@code traceId} / {@code spanId} and the
     * filter above supplies the request id; the principal is the one
     * correlation field the platform does not provide on either stack. It is
     * registered only when an application exposes a principal at all, so a
     * reactive application with no security wiring is unaffected.
     * </p>
     *
     * @param  securityContextAccessor the accessor the principal is read
     *                                 through.
     * @return                         the configured reactive filter.
     */
    @Bean
    @ConditionalOnBean(SecurityContextAccessor.class)
    @ConditionalOnMissingBean
    public ReactiveUserContextFilter ultimaNexusReactiveUserContextFilter(
        final SecurityContextAccessor securityContextAccessor) {

        ContextRegistry.getInstance().registerThreadLocalAccessor(new UserContextThreadLocalAccessor());
        Hooks.enableAutomaticContextPropagation();
        return new ReactiveUserContextFilter(securityContextAccessor);
    }
}
