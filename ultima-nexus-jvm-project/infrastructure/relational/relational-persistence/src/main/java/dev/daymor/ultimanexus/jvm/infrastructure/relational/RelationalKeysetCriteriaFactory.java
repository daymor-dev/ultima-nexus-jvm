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
import java.util.Map;

import org.springframework.data.relational.core.query.Criteria;

import dev.daymor.ultimanexus.jvm.application.contract.pagination.PageRequest;

/**
 * Builds the keyset predicate that positions a cursor-mode query after (or
 * before) a boundary row.
 *
 * <p>
 * Keyset pagination asks the database for "the rows that sort strictly after
 * this one", which is a lexicographic comparison over the sort keys, not a
 * simple {@code >} on the first one. For a query sorted by
 * {@code (a ASC, b DESC, id ASC)} and a boundary row {@code (a0, b0, id0)},
 * the rows after it are:
 * </p>
 *
 * <pre>{@code
 * a > a0
 *   OR (a = a0 AND (b < b0
 *   OR (b = b0 AND id > id0)))
 * }</pre>
 *
 * <p>
 * Each key is compared in the direction that key is sorted — note {@code b}
 * uses {@code <} because it sorts descending — and the trailing id, which is
 * unique, terminates the recursion so no two rows can tie on the whole
 * keyset. Reversing every comparison yields the "before" predicate for
 * backwards paging.
 * </p>
 *
 * <p>
 * This is what makes cursor pagination stable under concurrent writes, and
 * why it does not degrade on deep pages the way {@code OFFSET} does: the
 * database seeks straight to the boundary using the sort index instead of
 * counting past every skipped row.
 * </p>
 *
 * {@snippet :
 *
 * Criteria keyset = RelationalKeysetCriteriaFactory.toCriteria(cursor, sortDirections, true);
 * }
 *
 * @author Malcolm Rozé
 * @see    "R2dbcQueryExecutor"
 * @since  0.9.0
 */
public final class RelationalKeysetCriteriaFactory {

    private RelationalKeysetCriteriaFactory() {

        // Not instantiable
    }

    /**
     * Which side of the boundary row a cursor request wants.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    public enum Traversal {

        /** The rows sorting after the boundary row. */
        AFTER,

        /** The rows sorting before the boundary row. */
        BEFORE;

        /**
         * Returns whether a key sorted in the given direction advances with a
         * {@code >} comparison under this traversal, and {@code <} otherwise.
         *
         * @param  ascending Whether the key sorts ascending.
         * @return           {@code true} when the comparison is {@code >}.
         */
        boolean advancesUpward(final boolean ascending) {

            return ascending == (this == AFTER);
        }
    }

    /**
     * Builds the lexicographic keyset predicate for the given cursor.
     *
     * @param  cursor    The boundary row's key values, in sort order with
     *                   the id last.
     * @param  ascending Whether each cursor key sorts ascending, in the same
     *                   order as the cursor's keyset.
     * @param  traversal Which side of the boundary row to select.
     * @return           The keyset predicate.
     */
    public static
        Criteria toCriteria(final PageRequest.Cursor cursor, final List<Boolean> ascending, final Traversal traversal) {

        final List<Map.Entry<String, Object>> keys = new ArrayList<>(cursor.keyset().entrySet());

        if (keys.isEmpty()) {

            return Criteria.empty();
        }
        return lexicographic(keys, ascending, traversal, 0);
    }

    private static Criteria lexicographic(
        final List<Map.Entry<String, Object>> keys, final List<Boolean> ascending, final Traversal traversal,
        final int index) {

        final Map.Entry<String, Object> key = keys.get(index);
        final Criteria strictlyBeyond = beyond(key, ascendingAt(ascending, index), traversal);

        if (index == keys.size() - 1) {

            return strictlyBeyond;
        }
        final Criteria tiedOnThisKey
            = Criteria.where(key.getKey()).is(key.getValue()).and(lexicographic(keys, ascending, traversal, index + 1));

        return strictlyBeyond.or(tiedOnThisKey);
    }

    private static
        Criteria beyond(final Map.Entry<String, Object> key, final boolean ascending, final Traversal traversal) {

        final Criteria.CriteriaStep step = Criteria.where(key.getKey());

        if (traversal.advancesUpward(ascending)) {

            return step.greaterThan(key.getValue());
        }
        return step.lessThan(key.getValue());
    }

    private static boolean ascendingAt(final List<Boolean> ascending, final int index) {

        if (index < ascending.size()) {

            return ascending.get(index);
        }
        return true;
    }
}
