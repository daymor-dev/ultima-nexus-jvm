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

import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArraySet;
import java.util.function.Function;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;

import org.jspecify.annotations.Nullable;
import org.springframework.orm.jpa.EntityManagerFactoryUtils;
import org.springframework.orm.jpa.SharedEntityManagerCreator;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * A static-accessor bridge giving Spring Data repository fragments
 * access to the transaction-aware {@link EntityManager} of the
 * persistence unit their caller's transaction was opened on, used by
 * the predicate-driven bulk-write fragments.
 *
 * <p>
 * Spring Data repositories are interfaces and cannot use constructor
 * injection, so the fragments reach their entity manager through this
 * static bridge instead. A Spring {@code @Bean} declared by the
 * framework auto-configuration (keeping the dependency direction
 * inward) registers its {@link EntityManagerFactory} here, and
 * {@link #execute(Function)} runs the supplied unit of work against
 * the matching entity manager. The bridge never hands the
 * {@link EntityManager} back to callers; the fragment expresses its
 * criteria build + {@code executeUpdate} / {@code flush} sequence
 * inside the callback so the bridge stays the single owner of the
 * reference.
 * </p>
 *
 * <p>
 * Every registered factory is kept, and the one to use is chosen per
 * call from the transaction bound to the calling thread. A single
 * "most recently registered" factory would be wrong whenever a JVM
 * holds more than one application context — a large test suite is the
 * common case, and a modular or multi-tenant application the
 * production one. Each context registers its own factory, so the last
 * one to start would win, and a repository belonging to any earlier
 * context would be handed an entity manager from a factory its
 * transaction was never opened on. That entity manager finds no
 * transaction on the thread and the write fails as though none were
 * active, even though the caller is inside one. Selecting the factory
 * that actually owns the caller's transaction keeps the entity
 * manager, its factory, and the transaction consistent no matter how
 * many contexts are alive.
 * </p>
 *
 * <p>
 * A filtered write MUST run inside the caller's transaction so the
 * {@code executeUpdate()} statement and any subsequent
 * {@code flush() / clear()} join the unit of work the service layer
 * opened. The resolved entity manager is exactly that
 * transaction-aware one, so calling it outside a transaction raises
 * Spring's {@code TransactionRequiredException} on the mutating call
 * — which the web layer maps to a clear error.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    FilteredWritePredicateBuilder
 * @since  0.9.0
 */
public final class FilteredWriteExecutorHolder {

    /** Every entity-manager factory registered by a live application context. */
    private static final Set<EntityManagerFactory> FACTORIES = new CopyOnWriteArraySet<>();

    /**
     * The most recently registered factory, used when the caller is not
     * inside a transaction — there is then nothing to match a factory
     * against, and the entity manager created from it raises the
     * transaction-required error the caller needs to see.
     */
    @SuppressWarnings("PMD.AvoidUsingVolatile")
    private static volatile @Nullable EntityManagerFactory newest;

    private FilteredWriteExecutorHolder() {

        // Not instantiable
    }

    /**
     * Registers an application context's entity-manager factory so the
     * repository fragments can resolve an entity manager from it. The
     * framework's filter auto-configuration calls this once per
     * context; registering the same factory twice is a no-op.
     *
     * @param entityManagerFactory The factory owning a persistence
     *                             context the writes may participate in.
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
     * Runs {@code work} against the transaction-aware
     * {@link EntityManager} of the persistence unit the calling
     * thread's transaction was opened on.
     *
     * <p>
     * When the thread carries a transaction, the entity manager it is
     * bound to is used directly. When it does not, a shared proxy is
     * created instead, so the mutating call raises Spring's
     * {@code TransactionRequiredException} — the diagnostic the caller
     * needs — rather than silently writing outside a transaction.
     * </p>
     *
     * @param  <R>                   the result type.
     * @param  work                  the unit of work (criteria build +
     *                               {@code executeUpdate} /
     *                               {@code flush} / {@code clear}).
     * @return                       the result of {@code work}.
     * @throws IllegalStateException When no factory is registered —
     *                               ensure the framework persistence
     *                               auto-configuration is on the
     *                               classpath.
     */
    public static <R> R execute(final Function<EntityManager, R> work) {

        final EntityManagerFactory factory = transactionalFactory();
        final EntityManager bound = EntityManagerFactoryUtils.getTransactionalEntityManager(factory);

        if (bound == null) {

            return work.apply(SharedEntityManagerCreator.createSharedEntityManager(factory));
        }
        return work.apply(bound);
    }

    /**
     * Returns the registered factory that owns the transaction bound
     * to the calling thread, falling back to the only registered
     * factory when the caller is not (yet) inside a transaction — the
     * entity manager created from it then raises the
     * transaction-required error on the mutating call, which is the
     * diagnostic the caller needs.
     *
     * @return                       The factory to resolve the entity
     *                               manager from.
     * @throws IllegalStateException When no factory is registered.
     */
    private static EntityManagerFactory transactionalFactory() {

        return FACTORIES.stream()
            .filter(TransactionSynchronizationManager::hasResource)
            .findFirst()
            .or(() -> Optional.ofNullable(newest))
            .orElseThrow(() -> new IllegalStateException(
                "FilteredWriteExecutorHolder is not wired but a predicate-driven bulk write was issued — ensure the"
                    + " framework auto-configuration 'configuration-spring-filter' is on the classpath and the"
                    + " Spring-managed EntityManagerFactory bean is available"));
    }
}
