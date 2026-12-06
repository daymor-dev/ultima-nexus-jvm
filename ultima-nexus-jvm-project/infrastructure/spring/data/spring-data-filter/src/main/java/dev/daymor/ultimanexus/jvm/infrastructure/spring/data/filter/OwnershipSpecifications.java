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

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;

import org.springframework.data.jpa.domain.Specification;

import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;

/**
 * Renders an {@link OwnershipScope} as the JPA predicate narrowing a query to
 * the rows the current subject may reach.
 *
 * <p>
 * Composed through the {@code customSpec()} seam rather than added to the
 * caller's filter, because a caller may combine their own criteria with
 * {@code OR} and an owner check inside that expression would widen the result
 * instead of narrowing it. As a separate conjunct it holds whatever the caller
 * asked for.
 * </p>
 *
 * <p>
 * An entity owned through a parent is narrowed by the parent's own columns: the
 * predicate walks the entity's to-one relationship to the parent first, so a
 * child is reachable exactly when its parent is.
 * </p>
 *
 * {@snippet :
 *
 * Specification<TagEntity> owned = OwnershipSpecifications.scoped(scope, policy);
 *
 * Specification<TagEntity> spec = filterBuilder.build(filter, owned);
 * }
 *
 * @author Malcolm Rozé
 * @see    OwnershipScope
 * @since  0.9.0
 */
public final class OwnershipSpecifications {

    /** The name a missing scope is reported under. */
    private static final String SCOPE_ARG = "scope";

    /** The name a missing policy is reported under. */
    private static final String POLICY_ARG = "policy";

    /** The identifier attribute every generated entity declares. */
    private static final String ID_ATTRIBUTE = "id";

    /** Separates the segments of a dotted owner path. */
    private static final String PATH_SEPARATOR = "\\.";

    private OwnershipSpecifications() {

        // Not instantiable
    }

    /**
     * Returns the specification admitting only the rows in scope.
     *
     * <p>
     * Rows the owner published are included when the scope reads them. A scope
     * matching nothing yields a predicate that is always false, so a
     * query still runs and still returns nothing — an anonymous caller on an
     * owned entity gets an empty page rather than an error, which is what keeps
     * the existence of other subjects' rows undisclosed.
     * </p>
     *
     * @param  <E>    the entity type the specification narrows.
     * @param  scope  the rows the subject may reach.
     * @param  policy what the entity declared.
     * @return        the specification, never {@code null}.
     */
    public static <E> Specification<E> scoped(final OwnershipScope scope, final OwnershipPolicy policy) {

        Objects.requireNonNull(scope, SCOPE_ARG);
        Objects.requireNonNull(policy, POLICY_ARG);

        return (root, query, builder) -> predicate(root, builder, scope, policy);
    }

    /**
     * Returns the specification admitting one row, by its identifier, only when
     * it is in scope.
     *
     * <p>
     * The by-id peer of {@link #scoped(OwnershipScope, OwnershipPolicy)}: a row
     * outside the scope is simply not found, so a lookup answers exactly as for
     * an identifier that never existed and cannot be used to learn that another
     * subject's row does. Passed the {@link OwnershipScope#writable()} scope, it
     * addresses the rows the subject may change.
     * </p>
     *
     * {@snippet :
     *
     * Optional<NoteEntity> mine = repository.findOne(OwnershipSpecifications.row(id, scope.writable(), policy));
     * }
     *
     * @param  <E>    the entity type the specification narrows.
     * @param  id     the row's identifier, as the entity's {@code id} attribute holds it.
     * @param  scope  the rows the subject may reach.
     * @param  policy the entity's ownership declaration.
     * @return        the specification.
     */
    public static <E> Specification<E> row(final Object id, final OwnershipScope scope, final OwnershipPolicy policy) {

        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(scope, SCOPE_ARG);
        Objects.requireNonNull(policy, POLICY_ARG);
        return (root, query, builder) -> builder.and(builder.equal(root.get(ID_ATTRIBUTE), id),
            predicate(root, builder, scope, policy));
    }

    /**
     * Builds the predicate for one query root.
     *
     * @param  root    the query root the predicate applies to.
     * @param  builder the criteria builder.
     * @param  scope   the rows the subject may reach.
     * @param  policy  what the entity declared.
     * @return         the predicate narrowing the query.
     */
    static Predicate predicate(
        final Root<?> root, final CriteriaBuilder builder, final OwnershipScope scope, final OwnershipPolicy policy) {

        if (scope.matchesNothing()) {

            return builder.disjunction();
        }
        final Path<?> parent = walk(root, policy.through());
        final Path<?> ownerPath = walk(parent, policy.ownerPath());
        final List<Predicate> reachable = new ArrayList<>();

        addNamedSubjects(reachable, builder, parent, ownerPath, scope, policy);

        if (scope.includesShared()) {

            reachable.add(ownerPath.isNull());
        }

        if (scope.includesPublished() && policy.publishable()) {

            reachable.add(builder.isTrue(parent.<Boolean>get(policy.publishedProperty())));
        }

        return builder.or(reachable.toArray(Predicate[]::new));
    }

    // The rows naming the subject as owner or as second subject, and the rows other subjects granted the subject.
    private static void addNamedSubjects(
        final List<Predicate> reachable, final CriteriaBuilder builder, final Path<?> parent, final Path<?> ownerPath,
        final OwnershipScope scope, final OwnershipPolicy policy) {

        final Object owner = scope.owner();

        if (owner != null && !scope.excludesOwner()) {

            reachable.add(builder.equal(ownerPath, owner));
        }

        if (owner != null && scope.includesParty() && policy.hasParty()) {

            reachable.add(builder.equal(parent.get(policy.partyAttribute()), owner));
        }

        if (!scope.grantedIds().isEmpty()) {

            reachable.add(parent.get(ID_ATTRIBUTE).in(scope.grantedIds()));
        }
    }

    private static Path<?> walk(final Path<?> origin, final String dottedPath) {

        Path<?> path = origin;

        if (dottedPath.isEmpty()) {

            return path;
        }

        for (final String segment: dottedPath.split(PATH_SEPARATOR)) {

            path = path.get(segment);
        }
        return path;
    }
}
