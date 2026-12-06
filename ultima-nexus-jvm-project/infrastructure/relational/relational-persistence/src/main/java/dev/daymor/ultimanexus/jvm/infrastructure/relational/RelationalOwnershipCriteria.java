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

package dev.daymor.ultimanexus.jvm.infrastructure.relational;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;

import org.springframework.data.relational.core.query.Criteria;
import org.springframework.data.relational.core.query.Criteria.CriteriaStep;

import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;

/**
 * Renders an {@link OwnershipScope} as the relational criteria narrowing a
 * query to the rows the current subject may reach.
 *
 * <p>
 * The reactive and JDBC peer of the JPA owner specification. Kept here in the
 * shared relational module so R2DBC and JDBC narrow rows identically: an owner
 * predicate that two backends disagreed about would be a data leak on
 * whichever got it wrong.
 * </p>
 *
 * <p>
 * {@link #and(Criteria, OwnershipScope, String, String)} wraps the caller's criteria
 * rather than joining its conditions. A caller may combine their own criteria
 * with {@code OR}, and an owner check placed inside that disjunction would
 * widen the result instead of narrowing it.
 * </p>
 *
 * {@snippet :
 *
 * Criteria requested = RelationalCriteriaFactory.toCriteria(filter);
 *
 * Criteria scoped = RelationalOwnershipCriteria.and(requested, scope, "account_id", "");
 * }
 *
 * @author Malcolm Rozé
 * @see    OwnershipScope
 * @since  0.9.0
 */
public final class RelationalOwnershipCriteria {

    /** The scope argument's name, for the null check both entry points share. */
    private static final String SCOPE_ARG = "scope";

    /** The owner-column argument's name, for the null check both entry points share. */
    private static final String OWNER_COLUMN_ARG = "ownerColumn";

    /** The published-column argument's name, for the null check both entry points share. */
    private static final String PUBLISHED_COLUMN_ARG = "publishedColumn";

    /** The column every owned row's identifier is stored in, which a read grant is matched against. */
    private static final String ID_COLUMN = "id";

    private RelationalOwnershipCriteria() {

        // Not instantiable
    }

    /**
     * Narrows the given criteria to the rows in scope.
     *
     * <p>
     * A scope matching nothing yields criteria no row satisfies, so the query
     * still runs and returns nothing — an anonymous caller on an owned entity
     * gets an empty page rather than an error, which keeps the existence of
     * other subjects' rows undisclosed.
     * </p>
     *
     * @param  requested       the criteria the caller's filter produced.
     * @param  scope           the rows the subject may reach.
     * @param  ownerColumn     the column holding the row's owner.
     * @param  publishedColumn the column holding the published flag, empty when
     *                         the entity cannot be published.
     * @return                 the narrowed criteria, never {@code null}.
     */
    public static Criteria and(
        final Criteria requested, final OwnershipScope scope, final String ownerColumn, final String publishedColumn) {

        return and(requested, scope, ownerColumn, publishedColumn, "");
    }

    /**
     * Narrows the given criteria to the rows in scope, including the rows
     * naming the subject in a second-subject column.
     *
     * @param  requested       the criteria the caller's filter produced.
     * @param  scope           the rows the subject may reach.
     * @param  ownerColumn     the column holding the row's owner.
     * @param  publishedColumn the column holding the published flag, empty when
     *                         the entity cannot be published.
     * @param  partyColumn     the column holding the second subject, empty when
     *                         the entity has none.
     * @return                 the narrowed criteria, never {@code null}.
     */
    public static Criteria and(
        final Criteria requested, final OwnershipScope scope, final String ownerColumn, final String publishedColumn,
        final String partyColumn) {

        Objects.requireNonNull(requested, "requested");
        Objects.requireNonNull(scope, SCOPE_ARG);
        Objects.requireNonNull(ownerColumn, OWNER_COLUMN_ARG);
        return RelationalConjunction.conjoin(requested, scoped(scope, ownerColumn, publishedColumn, partyColumn));
    }

    /**
     * The owner criteria alone, for a query that has no caller filter to
     * compose with.
     *
     * @param  scope           the rows the subject may reach.
     * @param  ownerColumn     the column holding the row's owner.
     * @param  publishedColumn the column holding the published flag, empty when
     *                         the entity cannot be published.
     * @return                 the owner criteria, never {@code null}.
     */
    public static Criteria scoped(final OwnershipScope scope, final String ownerColumn, final String publishedColumn) {

        return scoped(scope, ownerColumn, publishedColumn, "");
    }

    /**
     * The owner criteria alone, including the rows naming the subject in a
     * second-subject column and the rows other subjects granted the subject.
     *
     * @param  scope           the rows the subject may reach.
     * @param  ownerColumn     the column holding the row's owner.
     * @param  publishedColumn the column holding the published flag, empty when
     *                         the entity cannot be published.
     * @param  partyColumn     the column holding the second subject, empty when
     *                         the entity has none.
     * @return                 the owner criteria, never {@code null}.
     */
    public static Criteria scoped(
        final OwnershipScope scope, final String ownerColumn, final String publishedColumn, final String partyColumn) {

        Objects.requireNonNull(scope, SCOPE_ARG);
        Objects.requireNonNull(ownerColumn, OWNER_COLUMN_ARG);
        Objects.requireNonNull(publishedColumn, PUBLISHED_COLUMN_ARG);
        Objects.requireNonNull(partyColumn, "partyColumn");

        final List<Reachable> reachable = new ArrayList<>();
        final Object owner = scope.owner();

        if (owner != null && !scope.excludesOwner()) {

            reachable.add(new Reachable(ownerColumn, step -> step.is(owner)));
        }

        addNamedSubjects(reachable, scope, partyColumn);

        if (scope.includesShared()) {

            reachable.add(new Reachable(ownerColumn, CriteriaStep::isNull));
        }

        if (scope.includesPublished() && !publishedColumn.isEmpty()) {

            reachable.add(new Reachable(publishedColumn, CriteriaStep::isTrue));
        }

        if (reachable.isEmpty()) {

            // Null is neither equal nor unequal to anything, so the pair is unsatisfiable for
            // every row including those with no owner — which a bare IS NULL would have admitted.
            return Criteria.where(ownerColumn).isNull().and(ownerColumn).isNotNull();
        }

        return anyOf(reachable);
    }

    private static
        void addNamedSubjects(final List<Reachable> reachable, final OwnershipScope scope, final String partyColumn) {

        final Object owner = scope.owner();

        if (owner != null && scope.includesParty() && !partyColumn.isEmpty()) {

            reachable.add(new Reachable(partyColumn, step -> step.is(owner)));
        }

        if (!scope.grantedIds().isEmpty()) {

            reachable.add(new Reachable(ID_COLUMN, step -> step.in(scope.grantedIds())));
        }
    }

    // Nested so the disjunction stays a unit: composed into a larger AND unparenthesised, the IS NULL
    // or published half would escape the conjunction and admit every unowned or published row.
    private static Criteria anyOf(final List<Reachable> reachable) {

        final Reachable first = reachable.get(0);
        final List<Reachable> rest = reachable.subList(1, reachable.size());
        Criteria any = first.condition().apply(Criteria.where(first.column()));

        if (rest.isEmpty()) {

            return any;
        }

        for (final Reachable next: rest) {

            any = next.condition().apply(any.or(next.column()));
        }

        return Criteria.empty().and(any);
    }

    /**
     * One way a row can be in scope: a column and the condition it must meet.
     *
     * @param column    the column the condition applies to.
     * @param condition completes the criteria step opened on the column.
     */
    private record Reachable(String column, Function<CriteriaStep, Criteria> condition) {}
}
