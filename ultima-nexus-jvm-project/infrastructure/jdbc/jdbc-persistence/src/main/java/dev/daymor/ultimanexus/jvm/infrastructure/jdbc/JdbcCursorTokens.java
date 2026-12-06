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

package dev.daymor.ultimanexus.jvm.infrastructure.jdbc;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.data.mapping.PersistentPropertyAccessor;
import org.springframework.data.relational.core.mapping.RelationalPersistentEntity;
import org.springframework.data.relational.core.mapping.RelationalPersistentProperty;

import dev.daymor.ultimanexus.jvm.application.contract.pagination.Order;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.PageRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Sort;

/**
 * Builds the keyset cursor token for each row of a cursor page, reading the
 * sort-key values off the mapped entity.
 *
 * <p>
 * A cursor page hands the caller one token per row so the next request can
 * seek straight to the boundary. The token carries the values of exactly
 * the columns the query sorted on, in the same order — which is why the
 * keyset ends on the unique id, matching the tiebreaker
 * {@link RelationalSortFactory} appends to the {@code ORDER BY}. Reading
 * those values goes through the Spring Data mapping metadata rather than
 * reflection, so a renamed column or a converted type stays correct.
 * </p>
 *
 * {@snippet :
 *
 * JdbcCursorTokens tokens = new JdbcCursorTokens(mappedEntity);
 *
 * List<PageRequest.Cursor> cursors = tokens.forRows(content, order);
 * }
 *
 * @param  <E> the mapped entity type the rows are read from.
 * @author     Malcolm Rozé
 * @see        JdbcQueryExecutor
 * @since      0.9.0
 */
final class JdbcCursorTokens<E> {

    /** The id property name — the keyset's final, unique tiebreaker. */
    private static final String ID_PROPERTY = "id";

    /** The mapping metadata supplying the keyset property values. */
    private final RelationalPersistentEntity<?> entity;

    /**
     * Creates a token builder bound to the mapped entity.
     *
     * @param mappedEntity the mapping metadata supplying property values.
     */
    JdbcCursorTokens(final RelationalPersistentEntity<?> mappedEntity) {

        this.entity = mappedEntity;
    }

    /**
     * Builds one cursor token per row, carrying the sort-key values.
     *
     * @param  rows  the page content, in the query's declared order.
     * @param  order the sort the query applied.
     * @return       one token per row, in the same order.
     */
    List<PageRequest.Cursor> forRows(final List<E> rows, final Order<E> order) {

        final List<String> keyset = keysetColumns(order);
        final List<PageRequest.Cursor> cursors = new ArrayList<>(rows.size());

        for (final E row: rows) {

            cursors.add(cursorFor(row, keyset));
        }
        return cursors;
    }

    // The keyset ends on the unique id so a cursor walk is total; RelationalSortFactory appends that
    // same tiebreaker to the ORDER BY, so the two stay in step.
    private static <E> List<String> keysetColumns(final Order<E> order) {

        final List<String> columns = new ArrayList<>();

        for (final Sort<? super E> sort: order) {

            columns.add(sort.property());
        }

        if (!columns.contains(ID_PROPERTY)) {

            columns.add(ID_PROPERTY);
        }
        return columns;
    }

    private PageRequest.Cursor cursorFor(final E row, final List<String> keyset) {

        final PersistentPropertyAccessor<E> accessor = entity.getPropertyAccessor(row);
        final Map<String, Object> values = new LinkedHashMap<>();

        for (final String property: keyset) {

            final RelationalPersistentProperty persistentProperty = entity.getPersistentProperty(property);

            if (persistentProperty != null) {

                values.put(property, accessor.getProperty(persistentProperty));
            }
        }
        return PageRequest.Cursor.forKeyset(values);
    }
}
