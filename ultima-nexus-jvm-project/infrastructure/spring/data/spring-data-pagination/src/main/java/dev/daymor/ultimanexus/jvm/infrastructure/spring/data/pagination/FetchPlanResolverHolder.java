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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.data.pagination;

import java.util.Objects;
import java.util.Set;

import jakarta.persistence.EntityManagerFactory;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.pagination.FetchPlan;

/**
 * A static-accessor bridge giving Spring Data repository fragments
 * access to the singleton {@link FetchPlanResolver} configured by
 * the framework auto-configuration.
 *
 * <p>
 * Spring Data repositories are interfaces and cannot use
 * constructor injection. The bridge mirrors the pattern used by
 * the generated {@code {Entity}CustomSpecResolver}: a Spring
 * {@code @Component} captures the singleton instance into its
 * {@code holder} field at construction time, and the
 * {@link #resolveProperties(Class, FetchPlan)} static method reads
 * the captured holder.
 * </p>
 *
 * <p>
 * Wire this component up via the framework auto-configuration
 * module {@code configuration-spring-pagination}; it is
 * intentionally not annotated {@code @Component} here so the
 * dependency direction stays inward — auto-configuration
 * declares it as a {@code @Bean}.
 * </p>
 *
 * {@snippet :
 *
 * Set<String> properties = FetchPlanResolverHolder.resolveProperties(CompanyEntity.class, plan);
 *
 * if (!properties.isEmpty()) {
 *
 *     // thread it through findBy(spec, fluentQuery -> fluentQuery.project(properties)...)
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FetchPlanResolver
 * @since  0.9.0
 */
public final class FetchPlanResolverHolder {

    /** Singleton holder captured at construction time, or {@code null} when no resolver is wired. */
    @SuppressWarnings("PMD.AvoidUsingVolatile")
    private static volatile @Nullable FetchPlanResolverHolder holder;

    /** The resolver instance held by this holder. */
    private final FetchPlanResolver resolver;

    /**
     * Creates a holder wrapping the given resolver and registers
     * itself in the static {@code holder} field so static lookups
     * succeed.
     *
     * @param entityManagerFactory The persistence-unit factory.
     */
    public FetchPlanResolverHolder(final EntityManagerFactory entityManagerFactory) {

        this.resolver = new FetchPlanResolver(Objects.requireNonNull(entityManagerFactory, "entityManagerFactory"));
        register(this);
    }

    /**
     * Captures the singleton instance into the static {@code holder}
     * field so static lookups from interface-based Spring Data
     * repository fragments succeed. Extracted to a static setter so
     * the capture happens outside any instance method, satisfying
     * SpotBugs' {@code ST_WRITE_TO_STATIC_FROM_INSTANCE_METHOD}
     * detector while keeping the singleton-capture pattern.
     *
     * @param instance The constructed holder instance.
     */
    private static void register(final FetchPlanResolverHolder instance) {

        holder = instance;
    }

    /**
     * Returns the resolved property set for the given entity
     * class and plan.
     *
     * <p>
     * Returns an empty set when {@code entityClass} is
     * {@code null} (the repository fragment opted out of
     * fetch-plan resolution) or when {@code plan} is empty (no
     * paths to resolve). In both cases the caller proceeds with
     * the no-fetch code path.
     * </p>
     *
     * <p>
     * When {@code entityClass} is non-{@code null} AND {@code plan}
     * is non-empty AND no holder is wired in the current
     * application context, raises {@link IllegalStateException}.
     * That state means the framework auto-configuration did not
     * register the resolver — typically because
     * {@code configuration-spring-pagination} is missing from the
     * classpath, or the application context loaded before the
     * Spring-managed {@code EntityManagerFactory} bean was
     * available. The error surfaces the misconfiguration loudly
     * rather than silently disabling the fetch plan and emitting
     * N+1 queries at runtime.
     * </p>
     *
     * @param  entityClass           The target entity class, or
     *                               {@code null} to opt out of
     *                               fetch-plan resolution.
     * @param  plan                  The fetch plan to resolve.
     * @param  <E>                   The entity type.
     * @return                       The resolved property set,
     *                               never {@code null}; empty
     *                               when no resolution is
     *                               needed.
     * @throws IllegalStateException if the holder is unwired
     *                               while a fetch plan is
     *                               actually requested.
     */
    public static <E> Set<String> resolveProperties(final @Nullable Class<E> entityClass, final FetchPlan plan) {

        Objects.requireNonNull(plan, "plan");

        if (entityClass == null || plan.isEmpty()) {

            return Set.of();
        }
        final FetchPlanResolverHolder current = holder;

        if (current == null) {

            throw new IllegalStateException("FetchPlanResolverHolder is not wired but a fetch plan was requested for "
                + entityClass.getSimpleName()
                + " with paths "
                + plan.paths()
                + " — ensure the framework auto-configuration 'configuration-spring-pagination' is on the classpath"
                + " and the Spring-managed EntityManagerFactory bean is available before paginated reads are issued");
        }
        return current.resolver.resolve(entityClass, plan);
    }
}
