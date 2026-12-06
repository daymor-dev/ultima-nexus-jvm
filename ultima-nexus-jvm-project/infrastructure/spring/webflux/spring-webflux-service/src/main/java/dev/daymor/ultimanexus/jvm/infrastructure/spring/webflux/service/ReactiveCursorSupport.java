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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.service;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;

import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.PageRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Sort;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Builds the per-row cursors a reactive {@code CursorPage} carries.
 *
 * <p>
 * A cursor is the key values of one boundary row, in the query's sort order,
 * with the row id last as the tiebreaker that uniquely orders rows tied on
 * every sort key. This builder produces exactly that: one cursor per row, in
 * row order, keyed by property name in an insertion-ordered map so the
 * persistence backend can reconstruct the keyset comparison in the same order
 * the {@code ORDER BY} used.
 * </p>
 *
 * <p>
 * The id is appended only when it is not already a sort key, so a query
 * explicitly ordered by id does not carry it twice.
 * </p>
 *
 * {@snippet :
 *
 * List<PageRequest.Cursor> cursors = ReactiveCursorSupport.cursorsFor(rows, query, service::keysetOf);
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveServiceFindAllPaged
 * @since  0.9.0
 */
public final class ReactiveCursorSupport {

    /** The id property name, which is every cursor's final tiebreaker. */
    private static final String ID_PROPERTY = "id";

    private ReactiveCursorSupport() {

        // Not instantiable
    }

    /**
     * Builds one cursor per row, keyed by the query's sort properties with
     * the row id as the trailing tiebreaker.
     *
     * @param  rows     The page's rows, in result order.
     * @param  query    The query whose ordering the cursors follow.
     * @param  keysetOf Reads one sort property's value off a row.
     * @param  <I>      The id type.
     * @param  <M>      The model type.
     * @return          One cursor per row, in the same order.
     */
    public static <
        I extends Comparable<? super I> & Serializable, M extends Identifiable<I>> List<PageRequest.Cursor>
        cursorsFor(final List<M> rows, final FindAllQuery<M> query, final BiFunction<M, String, Object> keysetOf) {

        final List<String> properties = sortProperties(query);
        final List<PageRequest.Cursor> cursors = new ArrayList<>(rows.size());

        for (final M row: rows) {

            cursors.add(PageRequest.Cursor.forKeyset(keyset(row, properties, keysetOf)));
        }
        return cursors;
    }

    private static <
        I extends Comparable<? super I> & Serializable, M extends Identifiable<I>> Map<String, Object>
        keyset(final M row, final List<String> properties, final BiFunction<M, String, Object> keysetOf) {

        final Map<String, Object> keyset = new LinkedHashMap<>();

        for (final String property: properties) {

            keyset.put(property, keysetOf.apply(row, property));
        }
        keyset.put(ID_PROPERTY, row.getId());
        return keyset;
    }

    private static <M> List<String> sortProperties(final FindAllQuery<M> query) {

        final List<String> properties = new ArrayList<>();

        for (final Sort<? super M> sort: query.order()) {

            if (!ID_PROPERTY.equals(sort.property())) {

                properties.add(sort.property());
            }
        }
        return properties;
    }
}
