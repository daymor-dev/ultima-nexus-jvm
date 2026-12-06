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

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.metamodel.Attribute;
import jakarta.persistence.metamodel.EntityType;
import jakarta.persistence.metamodel.PluralAttribute;

import dev.daymor.ultimanexus.jvm.application.contract.pagination.FetchPlan;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;

/**
 * Validates a vendor-neutral {@link FetchPlan} against the JPA
 * metamodel and converts its dotted paths into a property set
 * acceptable to Spring Data's
 * {@code FluentQuery.FetchableFluentQuery#project(Collection)}
 * call. Spring Data internally translates the property set into a
 * JPA {@code EntityGraph} hint on the underlying query.
 *
 * <p>
 * <strong>Multiple-bag-fetch guard.</strong> When a plan contains
 * more than one top-level path that resolves to a {@code *ToMany}
 * relationship (excluding {@code Map}-typed associations) on the
 * target entity, the resolver rejects the plan with
 * {@link InvalidInputException}. Hibernate would otherwise raise
 * {@code MultipleBagFetchException} (or silently merge in-memory
 * with quadratic cost). The user-facing remedy is to issue
 * separate requests, one per collection.
 * </p>
 *
 * <p>
 * Unknown attributes (typos in {@code ?expand=}) raise
 * {@link InvalidInputException} so a stray segment surfaces as a
 * {@code 400 Bad Request} instead of a silent no-op.
 * </p>
 *
 * {@snippet :
 *
 * FetchPlanResolver resolver = new FetchPlanResolver(entityManagerFactory);
 *
 * Set<String> properties = resolver.resolve(CompanyEntity.class, FetchPlan.of("address", "tags"));
 *
 * if (!properties.isEmpty()) {
 *
 *     // thread it through findBy(spec, fluentQuery -> fluentQuery.project(properties)...)
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FetchPlan
 * @since  0.9.0
 */
public final class FetchPlanResolver {

    /** Path-segment separator. */
    private static final char DOT = '.';

    /**
     * Maximum top-level collection paths permitted per fetch plan (Hibernate's {@code MultipleBagFetchException}
     * guard).
     */
    private static final int MAX_TOP_LEVEL_COLLECTIONS = 1;

    /** The Spring-managed entity manager factory used to inspect the JPA metamodel. */
    private final EntityManagerFactory entityManagerFactory;

    /**
     * Creates a resolver bound to the given factory.
     *
     * @param entityManagerFactory The persistence-unit factory.
     */
    public FetchPlanResolver(final EntityManagerFactory entityManagerFactory) {

        this.entityManagerFactory = Objects.requireNonNull(entityManagerFactory, "entityManagerFactory");
    }

    /**
     * Validates the given fetch plan against {@code entityClass}'s
     * JPA metamodel and returns the dotted paths as an
     * insertion-ordered, unmodifiable {@link Set} suitable for the
     * Spring Data fluent-query {@code project(Collection)} call.
     *
     * @param  entityClass           The target entity class.
     * @param  plan                  The fetch plan describing
     *                               dotted relationship paths.
     * @param  <E>                   The entity type.
     * @return                       An ordered, unmodifiable set
     *                               of dotted property paths;
     *                               empty when the plan is empty.
     * @throws InvalidInputException if the plan contains more
     *                               than one {@code *ToMany}
     *                               top-level path or references
     *                               an unknown attribute.
     */
    public <E> Set<String> resolve(final Class<E> entityClass, final FetchPlan plan) {

        Objects.requireNonNull(entityClass, "entityClass");
        Objects.requireNonNull(plan, "plan");

        if (plan.isEmpty()) {

            return Set.of();
        }

        try (EntityManager entityManager = entityManagerFactory.createEntityManager()) {

            final EntityType<E> entityType = entityManager.getMetamodel().entity(entityClass);
            rejectMultipleTopLevelCollections(entityType, plan, entityClass);
        }
        return Collections.unmodifiableSet(new LinkedHashSet<>(plan.paths()));
    }

    private static <E> void rejectMultipleTopLevelCollections(
        final EntityType<E> entityType, final FetchPlan plan, final Class<E> entityClass) {

        final List<String> collectionPaths = new ArrayList<>(plan.paths().size());

        for (final String path: plan.paths()) {

            final int firstDot = path.indexOf(DOT);
            final String head;

            if (firstDot < 0) {

                head = path;
            } else {

                head = path.substring(0, firstDot);
            }
            final Attribute<? super E, ?> attribute = lookupAttribute(entityType, head, entityClass);

            if (attribute.isCollection()
                && ((PluralAttribute<? super E, ?, ?>) attribute).getCollectionType()
                    != PluralAttribute.CollectionType.MAP) {

                collectionPaths.add(head);
            }
        }

        if (collectionPaths.size() > MAX_TOP_LEVEL_COLLECTIONS) {

            throw new InvalidInputException(
                "multiple collection-typed expand paths cannot be combined in a single request: "
                    + collectionPaths
                    + " — issue separate requests, one per collection");
        }
    }

    private static <E> Attribute<? super E, ?> lookupAttribute(
        final EntityType<E> entityType, final String name, final Class<E> entityClass) {

        try {

            return entityType.getAttribute(name);
        } catch (final IllegalArgumentException ignored) {

            throw new InvalidInputException(
                "unknown expand attribute '" + name + "' on entity " + entityClass.getSimpleName());
        }
    }
}
