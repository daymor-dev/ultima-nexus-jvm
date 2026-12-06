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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.data.filter;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArraySet;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;

import org.jspecify.annotations.Nullable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import dev.daymor.ultimanexus.jvm.application.contract.filter.AggregateRequest;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;

/**
 * A static-accessor bridge giving Spring Data repository fragments
 * access to the singleton {@link EntityManager} configured by the
 * framework auto-configuration.
 *
 * <p>
 * Spring Data repositories are interfaces and cannot use
 * constructor injection. The bridge mirrors the pattern used by
 * {@code FetchPlanResolverHolder}: a Spring {@code @Component}
 * captures the singleton {@link EntityManager} into its
 * {@code holder} field at construction time, and the
 * {@link #execute(Class, AggregateRequest, FilterRequest, InverseRelationshipRegistry, Specification)}
 * static method reads the captured holder.
 * </p>
 *
 * <p>
 * Wire this component up via the framework auto-configuration
 * module {@code configuration-spring-filter}; it is intentionally
 * not annotated {@code @Component} here so the dependency
 * direction stays inward — auto-configuration declares it as a
 * {@code @Bean}.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    AggregateQueryBuilder
 * @since  0.9.0
 */
public final class AggregateExecutorHolder {

    /** Every entity-manager factory registered by a live application context. */
    private static final Set<EntityManagerFactory> FACTORIES = new CopyOnWriteArraySet<>();

    /**
     * The most recently registered factory, used only when the caller is
     * outside any transaction.
     *
     * <p>
     * A transaction is what identifies the caller's persistence unit here,
     * because it is bound to the thread against the factory that opened
     * it. The framework's aggregate service is
     * {@code @Transactional(readOnly = true)}, so every request arriving
     * through the application reaches this bridge inside one and resolves
     * its factory exactly. Only a caller that reaches the output port
     * directly — bypassing the service — arrives without one, and there
     * is then nothing to match a factory against. The newest registration
     * is the closest available stand-in, and in a single-context
     * application it is always the right one.
     * </p>
     */
    @SuppressWarnings("PMD.AvoidUsingVolatile")
    private static volatile @Nullable EntityManagerFactory newest;

    private AggregateExecutorHolder() {

        // Not instantiable
    }

    /**
     * Registers an application context's entity-manager factory so the
     * repository fragments can open an entity manager on it.
     *
     * <p>
     * Every registered factory is kept, and {@link #execute} prefers the
     * one owning the transaction bound to the calling thread. A JVM can
     * hold several application contexts at once — a large test suite is
     * the common case, a modular or multi-tenant application the
     * production one — and each registers its own factory, so a single
     * "most recently registered" reference would send a repository from
     * an earlier context to a persistence unit its caller never opened.
     * </p>
     *
     * @param entityManagerFactory The persistence-unit factory.
     */
    public static void register(final EntityManagerFactory entityManagerFactory) {

        Objects.requireNonNull(entityManagerFactory, "entityManagerFactory");
        FACTORIES.add(entityManagerFactory);
        setNewest(entityManagerFactory);
    }

    private static void setNewest(final EntityManagerFactory entityManagerFactory) {

        newest = entityManagerFactory;
    }

    /**
     * Executes an aggregate request against the bound entity
     * manager.
     *
     * @param  entityClass           The target entity class.
     * @param  aggregate             The aggregate request.
     * @param  filter                The filter request scoping the rows.
     * @param  inverseRegistry       The inverse-relationship registry
     *                               consulted by predicate composition.
     * @param  custom                The optional custom spec composed
     *                               with the filter via
     *                               {@link Specification#and(Specification)}.
     * @param  <E>                   The entity type.
     * @return                       The marshalled rows.
     * @throws IllegalStateException When the holder is unwired.
     */
    public static <E> List<Map<String, @Nullable Object>> execute(
        final Class<E> entityClass, final AggregateRequest aggregate, final FilterRequest filter,
        final InverseRelationshipRegistry inverseRegistry, final @Nullable Specification<E> custom) {

        Objects.requireNonNull(entityClass, "entityClass");
        Objects.requireNonNull(aggregate, "aggregate");
        Objects.requireNonNull(filter, "filter");
        Objects.requireNonNull(inverseRegistry, "inverseRegistry");

        try (EntityManager entityManager = requireWired(entityClass).createEntityManager()) {

            return new AggregateQueryBuilder<>(entityManager, entityClass, inverseRegistry).execute(aggregate, filter,
                custom);
        }
    }

    private static EntityManagerFactory requireWired(final Class<?> entityClass) {

        return FACTORIES.stream()
            .filter(TransactionSynchronizationManager::hasResource)
            .findFirst()
            .or(() -> Optional.ofNullable(newest))
            .orElseThrow(() -> new IllegalStateException(
                "AggregateExecutorHolder is not wired but an aggregate request was issued for "
                    + entityClass.getSimpleName()
                    + " — ensure the framework auto-configuration 'configuration-spring-filter' is on the classpath"
                    + " and the Spring-managed EntityManagerFactory bean is available before aggregate reads are"
                    + " issued"));
    }
}
