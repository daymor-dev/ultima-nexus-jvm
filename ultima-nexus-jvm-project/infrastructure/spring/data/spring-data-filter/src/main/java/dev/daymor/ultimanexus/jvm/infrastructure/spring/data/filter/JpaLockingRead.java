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

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.metamodel.EntityType;
import jakarta.persistence.metamodel.SingularAttribute;

import org.jspecify.annotations.Nullable;
import org.springframework.data.jpa.domain.Specification;

import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;

/**
 * The locking read of a {@link JpaConditionalWriter}: the one row that matches
 * a condition, read under a pessimistic write lock.
 *
 * <p>
 * The row, the condition and — for a versioned entity — the expected version
 * are one {@code WHERE} clause of a {@code SELECT … FOR UPDATE}, so the
 * database decides which row matches while granting the lock.
 * </p>
 *
 * {@snippet :
 *
 * Optional<TokenEntity> locked = JpaLockingRead.lockMatching(entityManager, TokenEntity.class,
 *     JpaLockingRead.byId(entityManager, TokenEntity.class, id), unspent, null);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class JpaLockingRead {

    private JpaLockingRead() {

        // Not instantiable
    }

    static <E> Specification<E> byId(final EntityManager entityManager, final Class<E> entityClass, final Object id) {

        Objects.requireNonNull(id, "id");
        final SingularAttribute<? super E,
            ?> idAttribute = entityType(entityManager, entityClass).getSingularAttributes()
                .stream()
                .filter(SingularAttribute::isId)
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException(entityClass.getSimpleName() + " declares no id"));

        return (root, query, builder) -> builder.equal(root.get(idAttribute), id);
    }

    static <E> boolean isVersioned(final EntityManager entityManager, final Class<E> entityClass) {

        return versionAttribute(entityType(entityManager, entityClass)).isPresent();
    }

    static <E> Optional<E> lockMatching(
        final EntityManager entityManager, final Class<E> entityClass, final Specification<E> row,
        final FilterRequest expected, final @Nullable Object expectedVersion) {

        final CriteriaBuilder builder = entityManager.getCriteriaBuilder();
        final CriteriaQuery<E> query = builder.createQuery(entityClass);
        final Root<E> root = query.from(entityClass);
        final List<Predicate> conjuncts = new ArrayList<>(3);
        addIfPresent(conjuncts, row.toPredicate(root, query, builder));
        addIfPresent(conjuncts, FilteredWritePredicateBuilder.build(expected, root, builder));

        if (expectedVersion != null) {

            versionAttribute(entityType(entityManager, entityClass))
                .ifPresent(version -> conjuncts.add(builder.equal(root.get(version), expectedVersion)));
        }
        query.select(root).where(conjuncts.toArray(Predicate[]::new));

        return lockFirst(entityManager, query);
    }

    private static <E> Optional<E> lockFirst(final EntityManager entityManager, final CriteriaQuery<E> query) {

        final List<E> matched
            = entityManager.createQuery(query).setLockMode(LockModeType.PESSIMISTIC_WRITE).getResultList();

        if (matched.isEmpty()) {

            return Optional.empty();
        }
        final E locked = matched.getFirst();
        // A row the persistence context already held comes back with the state it was first read with, not
        // the state the lock was granted on; re-reading it under the lock is what the write must build on.
        entityManager.refresh(locked);
        return Optional.of(locked);
    }

    private static <E> EntityType<E> entityType(final EntityManager entityManager, final Class<E> entityClass) {

        return entityManager.getMetamodel().entity(entityClass);
    }

    private static <E> Optional<SingularAttribute<? super E, ?>> versionAttribute(final EntityType<E> type) {

        return type.getSingularAttributes().stream().filter(SingularAttribute::isVersion).findFirst();
    }

    private static void addIfPresent(final List<Predicate> conjuncts, final @Nullable Predicate predicate) {

        if (predicate != null) {

            conjuncts.add(predicate);
        }
    }
}
