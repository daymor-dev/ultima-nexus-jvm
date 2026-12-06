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
import java.util.Collections;
import java.util.List;

import org.springframework.data.domain.Sort;

import dev.daymor.ultimanexus.jvm.application.contract.pagination.Order;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.PageRequest;
import dev.daymor.ultimanexus.jvm.infrastructure.relational.RelationalKeysetCriteriaFactory.Traversal;

/**
 * Translates the framework's neutral {@link Order} into a Spring Data
 * {@link Sort}, and derives the keyset-walk direction a cursor page needs.
 *
 * <p>
 * Both relational backends — the blocking Spring Data JDBC executor and the
 * reactive Spring Data R2DBC one — sort and walk cursors identically,
 * because {@link Sort} and the keyset predicate are
 * {@code spring-data-relational} concerns rather than driver concerns. The
 * translation therefore lives here once instead of being copied per
 * backend.
 * </p>
 *
 * {@snippet :
 *
 * Sort sort = RelationalSortFactory.sort(query.order());
 *
 * Sort walk = RelationalSortFactory.sortFor(Traversal.BEFORE, query.order());
 * }
 *
 * @author Malcolm Rozé
 * @see    RelationalKeysetCriteriaFactory
 * @since  0.9.0
 */
public final class RelationalSortFactory {

    /**
     * The synthetic relevance sort key. It names no column: relevance is a
     * {@code ts_rank} expression the Criteria API cannot order by, so a
     * backend that supports full-text search applies the ranking when it
     * resolves the match, and the sort translation drops the key rather
     * than emitting it as a column that does not exist.
     */
    public static final String SEARCH_RANK_SORT_KEY = "_searchRank";

    /** The id column name — the default ordering tiebreaker. */
    private static final String ID_COLUMN = "id";

    private RelationalSortFactory() {

        // Not instantiable
    }

    /**
     * Returns the keyset traversal direction the cursor request walks in.
     *
     * @param  request the cursor page request.
     * @return         {@link Traversal#BEFORE} when paging backwards,
     *                 {@link Traversal#AFTER} otherwise.
     */
    public static Traversal traversalOf(final PageRequest request) {

        if (request.mode() == PageRequest.Mode.CURSOR_PREVIOUS) {

            return Traversal.BEFORE;
        }
        return Traversal.AFTER;
    }

    /**
     * Returns the sort the database applies for a cursor walk in the given
     * direction.
     *
     * <p>
     * Paging backwards must walk away from the cursor, so the database sorts
     * in the reverse direction to bring the adjacent rows into the
     * {@code LIMIT} window; the caller flips the page back so rows are always
     * returned in the query's declared order.
     * </p>
     *
     * @param  <E>       the entity type the order sorts.
     * @param  traversal the keyset traversal direction.
     * @param  order     the framework's neutral sort order.
     * @return           the sort to apply to the query.
     */
    public static <E> Sort sortFor(final Traversal traversal, final Order<E> order) {

        final Sort querySort = sort(order);

        if (traversal == Traversal.AFTER) {

            return querySort;
        }
        return reverse(querySort);
    }

    /**
     * Returns a copy of the rows in reverse order, used to flip a
     * backwards-walked cursor page back into the declared order.
     *
     * @param  <T>  the row type.
     * @param  rows the rows as the database returned them.
     * @return      a reversed copy of the rows.
     */
    public static <T> List<T> reversed(final List<T> rows) {

        final List<T> flipped = new ArrayList<>(rows);
        Collections.reverse(flipped);
        return flipped;
    }

    /**
     * Returns the ascending flag of each sort key, in order, for building the
     * lexicographic keyset predicate.
     *
     * @param  <E>   the entity type the order sorts.
     * @param  order the framework's neutral sort order.
     * @return       one flag per sort key, {@code true} when ascending.
     */
    public static <E> List<Boolean> ascendingFlags(final Order<E> order) {

        final List<Boolean> flags = new ArrayList<>();

        for (final Sort.Order entry: sort(order)) {

            flags.add(entry.isAscending());
        }
        return flags;
    }

    // Spring Data's Sort is imported (the dominant set); the framework's identically-named pagination
    // Sort is referenced by FQN below to resolve the vendor-boundary collision (no Java import-as).
    /**
     * Translates the framework's neutral order into a Spring Data
     * {@link Sort}, appending the id tiebreaker the keyset predicate needs.
     *
     * @param  <E>   the entity type the order sorts.
     * @param  order the framework's neutral sort order.
     * @return       the equivalent Spring Data sort.
     */
    public static <E> Sort sort(final Order<E> order) {

        final List<Sort.Order> orders = new ArrayList<>();

        for (final dev.daymor.ultimanexus.jvm.application.contract.pagination.Sort<? super E> entry: order) {

            if (SEARCH_RANK_SORT_KEY.equals(entry.property())) {

                continue;
            }

            if (entry.isAscending()) {

                orders.add(Sort.Order.asc(entry.property()));
            } else {

                orders.add(Sort.Order.desc(entry.property()));
            }
        }
        appendIdTiebreaker(orders);
        return Sort.by(orders);
    }

    private static Sort reverse(final Sort sort) {

        final List<Sort.Order> flipped = new ArrayList<>();

        for (final Sort.Order entry: sort) {

            if (entry.isAscending()) {

                flipped.add(Sort.Order.desc(entry.getProperty()));
            } else {

                flipped.add(Sort.Order.asc(entry.getProperty()));
            }
        }
        return Sort.by(flipped);
    }

    // The keyset cursor predicate ends on the unique id, so the ORDER BY must too: without a final id
    // tiebreaker, rows that tie on the requested sort keys come back in an arbitrary order the cursor
    // boundary cannot match, and a cursor walk drops or repeats those rows. The tiebreaker is appended
    // only when the request does not already sort on id, and always ascending to match the keyset.
    private static void appendIdTiebreaker(final List<Sort.Order> orders) {

        for (final Sort.Order entry: orders) {

            if (ID_COLUMN.equals(entry.getProperty())) {

                return;
            }
        }
        orders.add(Sort.Order.asc(ID_COLUMN));
    }
}
