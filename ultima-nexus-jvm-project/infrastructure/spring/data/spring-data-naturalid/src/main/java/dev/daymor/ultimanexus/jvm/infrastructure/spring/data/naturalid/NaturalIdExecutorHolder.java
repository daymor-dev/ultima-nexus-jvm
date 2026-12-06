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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.data.naturalid;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArraySet;
import java.util.function.Function;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;

import org.hibernate.KeyType;
import org.hibernate.Session;
import org.jspecify.annotations.Nullable;
import org.springframework.orm.jpa.EntityManagerFactoryUtils;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * A static-accessor bridge giving the generated
 * {@link RepositoryFindByBusinessKey} fragment access to the singleton
 * {@link EntityManagerFactory} so a business-key lookup can load through
 * Hibernate's natural-id access.
 *
 * <p>
 * Spring Data repositories are interfaces and cannot use constructor
 * injection, and a derived {@code findBy<Key>} method bypasses the
 * natural-id cache (it always hits the database). This bridge mirrors the
 * pattern used by {@code AggregateExecutorHolder}: a Spring {@code @Bean}
 * captures the singleton {@link EntityManagerFactory} at construction
 * time, and the lookups unwrap an {@link EntityManager} to a Hibernate
 * {@link Session} and load via
 * {@link Session#find(Class, Object, jakarta.persistence.FindOption...)}
 * with {@link org.hibernate.KeyType#NATURAL} — a single business-key value
 * for a single-attribute natural id, or an attribute-name-to-value map for
 * a compound one — so the lookup uses the natural-id cache when the entity
 * declares {@code @NaturalIdCache}.
 * </p>
 *
 * <p>
 * The lookup joins the caller's active transaction when one is present
 * (so it reads the same consistent, committed snapshot as the surrounding
 * read-only service transaction); it falls back to a self-contained
 * transaction on a fresh {@link EntityManager} only when invoked outside
 * any transaction.
 * </p>
 *
 * <p>
 * Wire this up via the framework auto-configuration module
 * {@code configuration-spring-naturalid}; it is intentionally not
 * annotated {@code @Component} here so the dependency direction stays
 * inward — auto-configuration declares it as a {@code @Bean}.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    RepositoryFindByBusinessKey
 * @since  0.9.0
 */
public final class NaturalIdExecutorHolder {

    /** The {@code entityClass} argument name shared by the null-checks. */
    private static final String ENTITY_CLASS = "entityClass";

    /** Every entity-manager factory registered by a live application context. */
    private static final Set<EntityManagerFactory> FACTORIES = new CopyOnWriteArraySet<>();

    /**
     * The most recently registered factory, used when the caller is not
     * inside a transaction — the lookup then opens its own short-lived
     * session and there is nothing to match a factory against.
     */
    @SuppressWarnings("PMD.AvoidUsingVolatile")
    private static volatile @Nullable EntityManagerFactory newest;

    private NaturalIdExecutorHolder() {

        // Not instantiable
    }

    /**
     * Registers an application context's entity-manager factory so the
     * repository fragment can resolve an entity manager from it.
     *
     * <p>
     * Every registered factory is kept rather than only the most recent
     * one, and {@link #findByBusinessKey} picks the factory that owns
     * the transaction bound to the calling thread. A JVM can hold
     * several application contexts at once — a large test suite is the
     * common case, a modular or multi-tenant application the production
     * one — and each registers its own factory. Keeping only the last
     * would hand a repository from any earlier context a factory its
     * transaction was never opened on, so the lookup would silently run
     * outside the caller's unit of work and miss its uncommitted state.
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
     * Loads the entity whose single {@code @NaturalId} attribute equals
     * {@code businessKey}, through Hibernate's natural-id access.
     *
     * @param  entityClass           The target entity class.
     * @param  businessKey           The business-key value to look up.
     * @param  <E>                   The entity type.
     * @return                       An {@link Optional} carrying the
     *                               entity when one matches, or empty.
     * @throws IllegalStateException When the holder is unwired.
     */
    public static <E> Optional<E> findByBusinessKey(final Class<E> entityClass, final Object businessKey) {

        Objects.requireNonNull(entityClass, ENTITY_CLASS);
        Objects.requireNonNull(businessKey, "businessKey");

        return inSession(requireWired(entityClass),
            session -> Optional.ofNullable(session.find(entityClass, businessKey, KeyType.NATURAL)));
    }

    @SuppressWarnings("PMD.CloseResource")
    private static <
        E> Optional<E> inSession(final EntityManagerFactory factory, final Function<Session, Optional<E>> lookup) {

        final EntityManager bound = EntityManagerFactoryUtils.getTransactionalEntityManager(factory);

        if (bound != null) {

            return lookup.apply(bound.unwrap(Session.class));
        }

        try (EntityManager entityManager = factory.createEntityManager()) {

            final Session session = entityManager.unwrap(Session.class);
            session.getTransaction().begin();
            final Optional<E> result = lookup.apply(session);
            session.getTransaction().commit();
            return result;
        }
    }

    private static EntityManagerFactory requireWired(final Class<?> entityClass) {

        return FACTORIES.stream()
            .filter(TransactionSynchronizationManager::hasResource)
            .findFirst()
            .or(() -> Optional.ofNullable(newest))
            .orElseThrow(() -> new IllegalStateException(
                "NaturalIdExecutorHolder is not wired but a business-key lookup was issued for "
                    + entityClass.getSimpleName()
                    + " — ensure the framework auto-configuration 'configuration-spring-naturalid' is on the classpath"
                    + " and the Spring-managed EntityManagerFactory bean is available before business-key reads are"
                    + " issued"));
    }

    /**
     * Loads the entity whose compound {@code @NaturalId} attributes equal
     * the supplied values, through Hibernate's natural-id access.
     *
     * <p>
     * {@code attributeValues} is an insertion-ordered map of natural-id
     * attribute name to its already-coerced value; the lookup is issued
     * via {@link Session#find(Class, Object, jakarta.persistence.FindOption...)}
     * with {@link org.hibernate.KeyType#NATURAL} and the attribute map so it
     * uses the natural-id cache when the entity declares
     * {@code @NaturalIdCache}.
     * </p>
     *
     * @param  entityClass           The target entity class.
     * @param  attributeValues       The natural-id attribute name to value
     *                               map (insertion-ordered).
     * @param  <E>                   The entity type.
     * @return                       An {@link Optional} carrying the entity
     *                               when one matches, or empty.
     * @throws IllegalStateException When the holder is unwired.
     */
    public static <
        E> Optional<E> findByBusinessKeys(final Class<E> entityClass, final Map<String, Object> attributeValues) {

        Objects.requireNonNull(entityClass, ENTITY_CLASS);
        Objects.requireNonNull(attributeValues, "attributeValues");

        return inSession(requireWired(entityClass),
            session -> Optional.ofNullable(session.find(entityClass, attributeValues, KeyType.NATURAL)));
    }
}
