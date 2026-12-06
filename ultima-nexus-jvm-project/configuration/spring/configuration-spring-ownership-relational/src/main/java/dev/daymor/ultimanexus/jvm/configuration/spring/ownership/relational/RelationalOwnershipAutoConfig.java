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

package dev.daymor.ultimanexus.jvm.configuration.spring.ownership.relational;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.data.r2dbc.core.R2dbcEntityTemplate;

import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipRegistry;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipResolver;
import dev.daymor.ultimanexus.jvm.application.contract.security.ReactiveGrantLookup;
import dev.daymor.ultimanexus.jvm.application.contract.security.ReactiveOwnedDataErasure;
import dev.daymor.ultimanexus.jvm.application.contract.security.ReactiveOwnedEntityEraser;
import dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.R2dbcGrantLookup;
import dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.R2dbcOwnedDataErasure;
import dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.R2dbcOwnershipResolver;
import dev.daymor.ultimanexus.jvm.infrastructure.relational.RelationalOwnershipResolver;

/**
 * Publishes the resolver a generated relational adapter narrows its reads with.
 *
 * <p>
 * The reactive and JDBC peer of the generated JPA ownership specification. A
 * generated adapter for an entity declaring {@code @OwnedBy} takes this bean as
 * a constructor argument and consults it on every read and by-id lookup, so the
 * rows a subject cannot reach are absent rather than refused.
 * </p>
 *
 * <p>
 * Ordered after the security auto-configuration because both
 * {@link OwnershipRegistry} and {@link OwnershipResolver} are defined there: a
 * {@code @ConditionalOnBean} evaluated before the bean it names is simply false,
 * which would leave every owned entity unable to start rather than unscoped.
 * </p>
 *
 * {@snippet :
 *
 * // A generated adapter receives it:
 * public PlaylistPersistenceAdapter(R2dbcEntityTemplate template, RelationalOwnershipResolver ownership) {
 *
 *     this.ownership = ownership;
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    RelationalOwnershipResolver
 * @since  0.9.0
 */
@AutoConfiguration(afterName = "dev.daymor.ultimanexus.jvm.configuration.spring.security.SecurityAutoConfig")
@ConditionalOnClass(RelationalOwnershipResolver.class)
public class RelationalOwnershipAutoConfig {

    /**
     * Registers the relational ownership resolver when none is already defined.
     *
     * <p>
     * Conditional on the registry and the scope resolver, which the security
     * wiring publishes unconditionally — an application with no owned entity
     * still gets this bean, backed by an empty registry, so a generated adapter
     * that consults it never depends on whether any entity happened to declare
     * ownership.
     * </p>
     *
     * @param  registry the declared policies, keyed by entity name.
     * @param  resolver the resolver turning a policy into the subject's scope.
     * @return          the configured relational resolver
     */
    @Bean
    @ConditionalOnBean({
        OwnershipRegistry.class, OwnershipResolver.class
    })
    @ConditionalOnMissingBean(RelationalOwnershipResolver.class)
    public RelationalOwnershipResolver ultimaNexusRelationalOwnershipResolver(
        final OwnershipRegistry registry, final OwnershipResolver resolver) {

        return new RelationalOwnershipResolver(registry, resolver);
    }

    /**
     * Registers the reactive ownership resolver a generated R2DBC adapter
     * narrows its reads with.
     *
     * <p>
     * Separate from the blocking bean because it narrows against a scope the
     * caller supplies rather than one it resolves. A generated reactive adapter is
     * subscribed by the R2DBC client's own pipeline, where neither the Reactor
     * context nor any thread-local survives, so a scope resolved there is always
     * anonymous and narrows every caller to the shared rows. The input port
     * resolves it on the request's thread instead and passes it down.
     * </p>
     *
     * @param  registry the declared policies, keyed by entity name.
     * @return          the configured reactive resolver
     */
    @Bean
    @ConditionalOnClass(name = "reactor.core.publisher.Mono")
    @ConditionalOnBean(OwnershipRegistry.class)
    @ConditionalOnMissingBean(R2dbcOwnershipResolver.class)
    public R2dbcOwnershipResolver ultimaNexusR2dbcOwnershipResolver(final OwnershipRegistry registry) {

        return new R2dbcOwnershipResolver(registry);
    }

    /**
     * Registers the lookup that finds the rows other subjects granted a caller
     * read access to ({@code @OwnedBy(readableVia = ...)}).
     *
     * <p>
     * The template is resolved when the first request asks, not when the bean is
     * created, so this bean does not depend on when the data configuration
     * registers it.
     * </p>
     *
     * @param  template the application's R2DBC template, resolved lazily.
     * @return          the lookup
     */
    @Bean
    @ConditionalOnClass(name = {
        "reactor.core.publisher.Mono", "org.springframework.data.r2dbc.core.R2dbcEntityTemplate"
    })
    @ConditionalOnMissingBean(ReactiveGrantLookup.class)
    public R2dbcGrantLookup ultimaNexusR2dbcGrantLookup(final ObjectProvider<R2dbcEntityTemplate> template) {

        return new R2dbcGrantLookup(template::getObject);
    }

    /**
     * Registers the reactive owner erasure over every generated reactive eraser.
     *
     * @param  erasers every generated reactive eraser.
     * @return         the erasure
     */
    @Bean
    @ConditionalOnClass(name = "reactor.core.publisher.Mono")
    @ConditionalOnMissingBean(ReactiveOwnedDataErasure.class)
    public ReactiveOwnedDataErasure ultimaNexusReactiveOwnedDataErasure(
        final ObjectProvider<ReactiveOwnedEntityEraser> erasers) {

        return new R2dbcOwnedDataErasure(erasers.orderedStream().toList());
    }
}
