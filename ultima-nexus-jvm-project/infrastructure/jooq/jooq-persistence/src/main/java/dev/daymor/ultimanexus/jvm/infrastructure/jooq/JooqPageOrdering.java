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

package dev.daymor.ultimanexus.jvm.infrastructure.jooq;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.jooq.Condition;
import org.jooq.Field;
import org.jooq.Record;
import org.jooq.SortField;
import org.jooq.Table;
import org.jooq.impl.DSL;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.pagination.CursorPageRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Order;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.PageRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Sort;

/**
 * Builds the ordering and keyset-cursor halves of a jOOQ page query.
 *
 * <p>
 * A page is its rows plus the order they came in, and for cursor mode the
 * seek predicate that resumes from a previous page. That is a distinct
 * concern from running the query, so it lives here and leaves the
 * executor to the reading.
 * </p>
 *
 * {@snippet :
 *
 * List<SortField<?>> fields = new JooqPageOrdering<>(table).sortFields(order, searchTerm);
 * }
 *
 * @param  <E> The entity type the page is ordered over.
 * @author     Malcolm Rozé
 * @see        JooqQueryExecutor
 * @since      0.9.0
 */
final class JooqPageOrdering<E> {

    /** The id column every generated table carries, and the cursor's tie-breaker. */
    private static final String ID_COLUMN = "id";

    /** The synthetic sort key ordering by full-text relevance. */
    private static final String SEARCH_RANK_SORT_KEY = "_searchRank";

    /** The generated full-text column a relevance sort ranks against. */
    private static final String SEARCH_VECTOR_COLUMN = "search_vector";

    /** The table being ordered. */
    private final Table<? extends Record> table;

    /**
     * Creates an ordering builder for one table.
     *
     * @param targetTable the generated table.
     */
    JooqPageOrdering(final Table<? extends Record> targetTable) {

        this.table = targetTable;
    }

    /**
     * Returns whether the sort key ranks by full-text relevance while the
     * request carries no term to rank against.
     *
     * <p>
     * Such a key is dropped rather than substituted: the remaining keys —
     * always including the id — still give a stable order, and there is
     * no constant SQL accepts in its place.
     * </p>
     *
     * @param  property   the sort key.
     * @param  searchTerm the request's search term, possibly {@code null}.
     * @return            whether to skip the key.
     */
    private static boolean rankWithoutTerm(final String property, final @Nullable String searchTerm) {

        return SEARCH_RANK_SORT_KEY.equals(property) && searchTerm == null;
    }

    /**
     * Resolves a column by name, failing clearly when it does not exist.
     *
     * @param  name the column name.
     * @return      the column.
     */
    @SuppressWarnings("unchecked")
    private Field<Object> objectField(final String name) {

        final Field<?> resolved = table.field(name);

        if (resolved == null) {

            throw new IllegalArgumentException(
                "Unknown sort / cursor field '" + name + "' on table " + table.getName() + '.');
        }
        return (Field<Object>) resolved;
    }

    List<SortField<?>> sortFields(final Order<E> order, final @Nullable String searchTerm) {

        final List<SortField<?>> fields = new ArrayList<>();
        boolean sortsOnId = false;

        for (final Sort<? super E> sort: order) {

            if (rankWithoutTerm(sort.property(), searchTerm)) {

                continue;
            }
            fields.add(sortField(sort.property(), sort.isAscending(), searchTerm));
            sortsOnId = sortsOnId || ID_COLUMN.equals(sort.property());
        }

        // Append the id as a final tiebreaker so rows tied on the requested sort keys come back in a
        // stable order across pages, unless the request already sorts on id.
        if (!sortsOnId) {

            fields.add(idField().asc());
        }
        return fields;
    }

    List<SortField<?>>
        cursorSortFields(final Order<E> order, final CursorPageRequest request, final @Nullable String searchTerm) {

        final boolean reversed = request.mode() == PageRequest.Mode.CURSOR_PREVIOUS;
        final List<SortField<?>> fields = new ArrayList<>();

        for (final Sort<? super E> sort: order) {

            if (rankWithoutTerm(sort.property(), searchTerm)) {

                continue;
            }
            fields.add(sortField(sort.property(), sort.isAscending() != reversed, searchTerm));
        }
        fields.add(sortField(ID_COLUMN, !reversed, searchTerm));
        return fields;
    }

    // The page holds the rows that follow the boundary row in the requested order: a row is past it on the first key
    // that differs, so each key is compared only where every key before it ties. Comparing each key on its own would
    // let a row through whenever any one key, the random id included, happens to be past the boundary.
    Condition seekCondition(final CursorPageRequest request, final Order<E> order) {

        if (request.cursor().isEmpty()) {

            return DSL.noCondition();
        }
        final Map<String, Object> values = request.cursor().get().keyset();
        final boolean after = request.mode() != PageRequest.Mode.CURSOR_PREVIOUS;
        final List<String> keyset = keysetColumns(order);
        final List<Boolean> ascending = new ArrayList<>(keyset.size());
        order.forEach(sort -> ascending.add(sort.isAscending()));
        ascending.add(Boolean.TRUE);
        final List<Condition> seek = new ArrayList<>(keyset.size());
        Condition tied = DSL.noCondition();

        for (int index = 0; index < keyset.size(); index++) {

            final Field<Object> field = objectField(keyset.get(index));
            final Object boundary = values.get(keyset.get(index));
            final Condition past;

            if (ascending.get(index) == after) {

                past = field.gt(boundary);
            } else {

                past = field.lt(boundary);
            }
            seek.add(tied.and(past));
            tied = tied.and(field.eq(boundary));
        }
        return DSL.or(seek);
    }

    PageRequest.Cursor cursorFor(final Record row, final List<String> keyset) {

        final Map<String, Object> values = new LinkedHashMap<>();

        for (final String column: keyset) {

            values.put(column, row.get(column));
        }
        return PageRequest.Cursor.forKeyset(values);
    }

    List<String> keysetColumns(final Order<E> order) {

        final List<String> columns = new ArrayList<>();

        for (final Sort<? super E> sort: order) {

            columns.add(sort.property());
        }
        columns.add(ID_COLUMN);
        return columns;
    }

    SortField<?> sortField(final String property, final boolean ascending, final @Nullable String searchTerm) {

        final Field<?> field;

        if (SEARCH_RANK_SORT_KEY.equals(property) && searchTerm != null) {

            field = searchRankField(searchTerm);
        } else {

            field = objectField(property);
        }

        if (ascending) {

            return field.asc();
        }
        return field.desc();
    }

    /**
     * Returns the relevance-ranking expression a {@code _searchRank} sort
     * orders by.
     *
     * <p>
     * Only called once a term is known to be present: the rank ranks
     * against the term the same request filtered on, and there is no
     * constant that stands in for it — SQL reads a bare integer in
     * {@code ORDER BY} as a select-list position and rejects a bare
     * {@code NULL} outright.
     * </p>
     *
     * @param  searchTerm the term to rank against, possibly {@code null}.
     * @return            the ranking expression.
     */
    Field<?> searchRankField(final String searchTerm) {

        return DSL.field("ts_rank({0}, plainto_tsquery('english', {1}))", Double.class,
            DSL.field(DSL.name(table.getName(), SEARCH_VECTOR_COLUMN)), DSL.val(searchTerm));
    }

    Field<?> idField() {

        return objectField(ID_COLUMN);
    }
}
