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

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication.Type;
import org.springframework.context.annotation.Bean;
import org.springframework.security.core.context.SecurityContextHolder;
import reactor.core.publisher.Hooks;

import dev.daymor.ultimanexus.jvm.application.contract.event.ReactiveInboundPrincipalBinder;
import dev.daymor.ultimanexus.jvm.application.contract.security.ReactiveGrantLookup;
import dev.daymor.ultimanexus.jvm.application.contract.security.ReactiveOwnershipPreviews;
import dev.daymor.ultimanexus.jvm.application.contract.security.ReactivePreviewLookup;
import dev.daymor.ultimanexus.jvm.application.contract.security.SecurityContextAccessor;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.security.reactive.ReactiveOwnershipPreviewSource;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.security.reactive.ReactiveOwnershipScopeSource;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.security.reactive.ReactiveScopeResolver;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.security.reactive.ReactiveSecurityContextAccessor;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.security.reactive.ReactiveSpringInboundPrincipalBinder;

/**
 * Registers the reactive {@link SecurityContextAccessor} on a WebFlux
 * application, in place of the thread-local one.
 *
 * <p>
 * A reactive request keeps its security context on the Reactor context, not on a
 * thread, so the servlet accessor reports that nobody is signed in for the whole
 * request. Nothing fails: field-level authorization applies its unauthenticated
 * branch, principal-stamped log records lose their user, and every generated
 * functional test on the servlet stack still passes. Selecting the accessor by
 * application type is what stops that.
 * </p>
 *
 * <p>
 * Ordered before {@link SecurityAutoConfig} so this accessor is the one that
 * registers; that configuration's own bean then backs off on the existing bean
 * rather than winning by declaration order.
 * </p>
 *
 * {@snippet :
 * # Nothing to configure — applies on a reactive web application.
 * # Always on: it is data-layer security, not HTTP enforcement.
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveSecurityContextAccessor
 * @since  0.9.0
 */
@AutoConfiguration(before = SecurityAutoConfig.class)
@ConditionalOnClass({
    SecurityContextHolder.class, ReactiveSecurityContextAccessor.class, Hooks.class
})
@ConditionalOnWebApplication(type = Type.REACTIVE)
public class ReactiveSecurityAutoConfig {

    /**
     * Registers the accessor that reads the principal from the Reactor context.
     *
     * <p>
     * Enabling Reactor's automatic context propagation is part of registering it,
     * not a separate opt-in: without the hook the accessor can see nothing, and an
     * accessor that always answers "nobody" is the silent failure this exists to
     * remove. The call is idempotent and global, so a context restart re-applies
     * it harmlessly.
     * </p>
     *
     * @return the reactive accessor.
     */
    @Bean
    @ConditionalOnMissingBean(SecurityContextAccessor.class)
    public SecurityContextAccessor ultimaNexusReactiveSecurityContextAccessor() {

        Hooks.enableAutomaticContextPropagation();
        return new ReactiveSecurityContextAccessor();
    }

    /**
     * Registers the binder that makes the principal a scheduled run is configured to act as the one the
     * Reactor context reports while the run's publisher is subscribed.
     *
     * @return the reactive principal binder.
     */
    @Bean
    @ConditionalOnMissingBean(ReactiveInboundPrincipalBinder.class)
    public ReactiveInboundPrincipalBinder ultimaNexusReactiveInboundPrincipalBinder() {

        return new ReactiveSpringInboundPrincipalBinder();
    }

    /**
     * Registers the source resolving a caller's row scope per subscription.
     *
     * <p>
     * Separate from the blocking {@code OwnershipResolver} because on this stack no
     * thread holds the caller. Measured on a WebFlux request: the controller handler,
     * the generated service and the generated adapter all run on
     * {@code reactor-tcp-epoll-*} with an empty thread-local security context, so the
     * caller is reachable only from inside a Reactor operator. The scope is therefore
     * resolved in the transport's own chain and passed down as a method argument — the
     * only carrier measured to survive, after six ambient ones were falsified.
     * </p>
     *
     * @param  grantLookup finds the rows other subjects granted the caller, when the store provides one.
     * @return             the reactive scope source.
     */
    @Bean
    @ConditionalOnMissingBean(ReactiveScopeResolver.class)
    public ReactiveScopeResolver ultimaNexusReactiveOwnershipScopeSource(
        final ObjectProvider<ReactiveGrantLookup> grantLookup) {

        return new ReactiveOwnershipScopeSource(grantLookup::getIfAvailable);
    }

    /**
     * Registers the reactive previews of the authenticated caller, serving the preview endpoints of entities whose
     * read grants declare one.
     *
     * @param  grantLookup   finds the rows other subjects granted the caller, when the store provides one.
     * @param  previewLookup reads the preview fields of those rows, when the store provides one.
     * @return               the reactive previews.
     */
    @Bean
    @ConditionalOnMissingBean(ReactiveOwnershipPreviews.class)
    public ReactiveOwnershipPreviews ultimaNexusReactiveOwnershipPreviews(
        final ObjectProvider<ReactiveGrantLookup> grantLookup,
        final ObjectProvider<ReactivePreviewLookup> previewLookup) {

        return new ReactiveOwnershipPreviewSource(grantLookup::getIfAvailable, previewLookup::getIfAvailable);
    }
}
