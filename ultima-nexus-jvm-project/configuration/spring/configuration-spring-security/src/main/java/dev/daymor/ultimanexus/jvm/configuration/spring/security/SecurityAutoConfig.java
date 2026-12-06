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

import java.util.List;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Conditional;
import org.springframework.security.core.context.SecurityContextHolder;

import dev.daymor.ultimanexus.jvm.application.contract.event.InboundPrincipalBinder;
import dev.daymor.ultimanexus.jvm.application.contract.security.EntityOwnershipContribution;
import dev.daymor.ultimanexus.jvm.application.contract.security.FieldAuthorizer;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnedDataErasure;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnedEntityEraser;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipGrantLookup;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipPreviews;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipRegistry;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipResolver;
import dev.daymor.ultimanexus.jvm.application.contract.security.RestrictedFieldRegistry;
import dev.daymor.ultimanexus.jvm.application.contract.security.RestrictedFieldRegistryContribution;
import dev.daymor.ultimanexus.jvm.application.contract.security.SecurityContextAccessor;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.security.PrincipalOwnershipPreviews;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.security.PrincipalOwnershipResolver;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.security.SpringInboundPrincipalBinder;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.security.SpringSecurityContextAccessor;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.security.SpringSecurityFieldAuthorizer;

/**
 * Spring Boot auto-configuration that registers the framework's
 * Spring Security adapters as the default
 * {@link SecurityContextAccessor} and {@link FieldAuthorizer}
 * beans.
 *
 * <p>
 * Activation is conditional on the classpath only: Spring Security must be
 * present ({@link SecurityContextHolder}). There is deliberately no property
 * switch. These beans are the data-layer security of the framework (principal
 * access, ownership scoping, owned-data erasure, restricted-field and
 * field-level authorisation) and generated code, the export and the
 * serializers depend on them whether or not HTTP requests are enforced. What
 * an application may switch off is the HTTP behaviour:
 * {@code ultima-nexus.security.filter-chain.mode=permit-all} and
 * {@code ultima-nexus.security.method-security.enabled=false}.
 * </p>
 *
 * <p>
 * Both bean definitions back off via
 * {@link ConditionalOnMissingBean} on the SPI type, so supplying a
 * custom {@link SecurityContextAccessor} or {@link FieldAuthorizer}
 * bean replaces the corresponding default — useful when an
 * application bridges to its own multi-tenant principal
 * resolution, claim-hydrated JWT principal, or non-role-based
 * field-access policy.
 * </p>
 *
 * <p>
 * The {@link FieldAuthorizer} bean is registered with the raw type
 * (no type argument), letting Spring satisfy any
 * {@code FieldAuthorizer<M>} injection point. The default
 * implementation is generic and consults
 * {@link SecurityContextAccessor#hasRole(String)} for any
 * {@code M} — no per-model wiring needed.
 * </p>
 *
 * {@snippet :
 * // Include this module (directly or transitively via a starter)
 * // on the classpath:
 * // implementation(projects.configurationSpringSecurity)
 * //
 * // The framework then wires the Spring Security adapters so
 * // generated code consuming SecurityContextAccessor /
 * // FieldAuthorizer finds the default beans.
 * //
 * // To override, declare your own bean of either type — this
 * // auto-config backs off via @ConditionalOnMissingBean.
 * //
 * // To run without HTTP enforcement, keep these beans and set in
 * // application.properties:
 * // ultima-nexus.security.filter-chain.mode=permit-all
 * }
 *
 * @author Malcolm Rozé
 * @see    SecurityContextAccessor
 * @see    FieldAuthorizer
 * @see    SpringSecurityContextAccessor
 * @see    SpringSecurityFieldAuthorizer
 * @since  0.9.0
 */
@AutoConfiguration
@ConditionalOnClass(SecurityContextHolder.class)
public class SecurityAutoConfig {

    /**
     * Registers the default
     * {@link SpringSecurityContextAccessor} as the application's
     * {@link SecurityContextAccessor} when none is already defined.
     *
     * @return the configured accessor
     */
    @Bean
    @ConditionalOnMissingBean(SecurityContextAccessor.class)
    @Conditional(NotReactiveWebApplication.class)
    public SecurityContextAccessor ultimaNexusSecurityContextAccessor() {

        return new SpringSecurityContextAccessor();
    }

    /**
     * Registers the {@link InboundPrincipalBinder} that makes the principal a
     * command line or a message consumer is configured to act as the one the
     * security context reports while its command runs, so an owned entity is
     * read and written in that principal's scope.
     *
     * <p>
     * Registered on a servlet or non-web application only, where the security
     * context is the thread-bound holder this binder writes; a reactive web
     * application reads the Reactor context instead. Registered only when the
     * event contract is on the classpath, so the security runtime does not
     * require the event modules.
     * </p>
     *
     * @return the inbound principal binder
     */
    @Bean
    @ConditionalOnClass(InboundPrincipalBinder.class)
    @ConditionalOnMissingBean(InboundPrincipalBinder.class)
    @Conditional(NotReactiveWebApplication.class)
    public InboundPrincipalBinder ultimaNexusInboundPrincipalBinder() {

        return new SpringInboundPrincipalBinder();
    }

    /**
     * Registers the {@link OwnershipRegistry} built from every generated
     * {@link EntityOwnershipContribution} on the context.
     *
     * <p>
     * An application with no owned entity gets an empty registry rather than no
     * bean, so a query seam can consult it unconditionally.
     * </p>
     *
     * @param  contributions every generated ownership contribution.
     * @return               the registry
     */
    @Bean
    @ConditionalOnMissingBean(OwnershipRegistry.class)
    public OwnershipRegistry ultimaNexusOwnershipRegistry(
        final ObjectProvider<EntityOwnershipContribution> contributions) {

        return OwnershipRegistry.of(contributions.orderedStream().toList());
    }

    /**
     * Registers the {@link OwnedDataErasure} over every generated
     * {@link OwnedEntityEraser} on the context.
     *
     * <p>
     * An application with no owned entity on a blocking store gets an erasure
     * covering nothing, so an account deletion can call it unconditionally.
     * </p>
     *
     * @param  erasers every generated eraser.
     * @return         the erasure
     */
    @Bean
    @ConditionalOnMissingBean(OwnedDataErasure.class)
    public OwnedDataErasure ultimaNexusOwnedDataErasure(final ObjectProvider<OwnedEntityEraser> erasers) {

        return new OwnedDataErasure(erasers.orderedStream().toList());
    }

    /**
     * Registers the default {@link PrincipalOwnershipResolver} as the
     * application's {@link OwnershipResolver} when none is already defined.
     *
     * <p>
     * The default matches the owner column against the principal's own name. An
     * application whose owner is something else declares its own bean and every
     * generated query follows it without regeneration.
     * </p>
     *
     * <p>
     * Conditional on the accessor rather than taking it unconditionally: this
     * configuration publishes no accessor on a reactive application — the
     * servlet one is gated on {@link NotReactiveWebApplication} and the reactive
     * peer lives in its own configuration — so an unconditional constructor
     * argument fails the whole class there, taking every other bean it declares
     * down with it.
     * </p>
     *
     * @param  accessor the {@link SecurityContextAccessor} bean to read the
     *                  subject from.
     * @param  lookups  the lookups finding the rows other subjects granted the
     *                  caller ({@code @OwnedBy(readableVia = ...)}), resolved
     *                  when the first request asks.
     * @return          the configured resolver
     */
    @Bean
    @ConditionalOnBean(SecurityContextAccessor.class)
    @ConditionalOnMissingBean(OwnershipResolver.class)
    public OwnershipResolver ultimaNexusOwnershipResolver(
        final SecurityContextAccessor accessor, final ObjectProvider<OwnershipGrantLookup> lookups) {

        return new PrincipalOwnershipResolver(accessor, () -> lookups.orderedStream().toList());
    }

    /**
     * Registers the default {@link PrincipalOwnershipPreviews} as the application's {@link OwnershipPreviews}
     * when none is already defined, serving the preview endpoints of entities whose read grants declare one.
     *
     * @param  accessor the accessor naming the caller.
     * @param  lookups  the grant lookups of the application's stores.
     * @return          the previews.
     */
    @Bean
    @ConditionalOnBean(SecurityContextAccessor.class)
    @ConditionalOnMissingBean(OwnershipPreviews.class)
    public OwnershipPreviews ultimaNexusOwnershipPreviews(
        final SecurityContextAccessor accessor, final ObjectProvider<OwnershipGrantLookup> lookups) {

        return new PrincipalOwnershipPreviews(accessor, () -> lookups.orderedStream().toList());
    }

    /**
     * Registers the default
     * {@link SpringSecurityFieldAuthorizer} as the application's
     * {@link FieldAuthorizer} when none is already defined. The raw
     * generic type lets Spring satisfy any
     * {@code FieldAuthorizer<M>} injection point because the
     * default implementation is model-agnostic.
     *
     * @param  accessor the {@link SecurityContextAccessor} bean to
     *                  delegate to.
     * @return          the configured authorizer
     */
    @Bean
    @ConditionalOnBean(SecurityContextAccessor.class)
    @ConditionalOnMissingBean(FieldAuthorizer.class)
    public FieldAuthorizer<Object> ultimaNexusFieldAuthorizer(final SecurityContextAccessor accessor) {

        return new SpringSecurityFieldAuthorizer<>(accessor);
    }

    /**
     * Registers the {@link SecurityExceptionHandler} controller
     * advice that maps Spring Security's
     * {@code AuthenticationException} and
     * {@code AccessDeniedException} to RFC 9457 problem-detail
     * responses (HTTP 401 / 403).
     *
     * @return the configured advice
     */
    @Bean
    @ConditionalOnMissingBean
    public SecurityExceptionHandler ultimaNexusSecurityExceptionHandler() {

        return new SecurityExceptionHandler();
    }

    /**
     * Registers the default {@link RestrictedFieldRegistry} that
     * aggregates every {@link RestrictedFieldRegistryContribution}
     * bean on the application context (one per
     * {@code @Secured(fieldAccess = true)} entity, plus any
     * hand-rolled contributions). Backs off when an application
     * supplies its own registry bean.
     *
     * @param  contributions every contribution bean on the context;
     *                       empty list when no field-restricted
     *                       entities exist.
     * @return               the merged registry.
     */
    @Bean
    @ConditionalOnMissingBean
    public RestrictedFieldRegistry ultimaNexusRestrictedFieldRegistry(
        final List<RestrictedFieldRegistryContribution> contributions) {

        return new DefaultRestrictedFieldRegistry(contributions);
    }
}
