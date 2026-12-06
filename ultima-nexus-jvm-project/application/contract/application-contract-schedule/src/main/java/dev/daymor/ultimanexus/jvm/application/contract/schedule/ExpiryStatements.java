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

package dev.daymor.ultimanexus.jvm.application.contract.schedule;

import java.util.Objects;

/**
 * The statements of a purge, shared by the blocking and the reactive runtime.
 *
 * <p>
 * Every rule of a purge selects the keys of the oldest matching rows, bounded by a {@code LIMIT}, and then deletes
 * exactly those keys. Deleting by key keeps the delete statement bounded on every database, where a
 * {@code DELETE ... LIMIT} is not portable. The delete repeats the rule's test, so a row that stopped matching
 * between the two statements is never removed: an unexpired row cannot be deleted by a purge, and a parent that
 * gained a child in the meantime is kept.
 * </p>
 *
 * <p>
 * The statements use named parameters: {@value #CUTOFF}, {@value #LIMIT} and {@value #IDS}. The oldest rows go
 * first, so an index on the compared column keeps each batch an index range scan rather than a table scan.
 * </p>
 *
 * {@snippet :
 *
 * String select = ExpiryStatements.select(target); // SELECT id FROM t WHERE c < :cutoff ORDER BY c LIMIT :limit
 * }
 *
 * @author Malcolm Rozé
 * @see    ExpiryTarget
 * @see    PurgeStep
 * @since  0.9.0
 */
public final class ExpiryStatements {

    /** The named parameter holding the cutoff. */
    public static final String CUTOFF = "cutoff";

    /** The named parameter holding the batch size. */
    public static final String LIMIT = "limit";

    /** The named parameter holding the keys to delete. */
    public static final String IDS = "ids";

    /** The name of the target argument, in the null checks. */
    private static final String TARGET = "target";

    /** The opening of a filter. */
    private static final String WHERE = " WHERE ";

    private ExpiryStatements() {

        // Not instantiable
    }

    /**
     * Returns the statement selecting the keys of the oldest expired rows.
     *
     * @param  target the table and columns to purge
     * @return        the {@code SELECT} statement.
     */
    public static String select(final ExpiryTarget target) {

        Objects.requireNonNull(target, TARGET);
        return selectWhere(target.table(), target.idColumn(), before(target.expiryColumn()), target.expiryColumn());
    }

    /**
     * Returns the statement deleting the selected keys that are still expired.
     *
     * @param  target the table and columns to purge
     * @return        the {@code DELETE} statement.
     */
    public static String delete(final ExpiryTarget target) {

        Objects.requireNonNull(target, TARGET);
        return deleteWhere(target.table(), target.idColumn(), before(target.expiryColumn()));
    }

    /**
     * Returns the statement selecting the keys of the oldest rows a test matches.
     *
     * @param  table     the table, possibly followed by an alias
     * @param  idColumn  the key column, qualified by the alias when there is one
     * @param  predicate the test, built from validated identifiers and named parameters only
     * @param  orderBy   the column the oldest rows are found by
     * @return           the {@code SELECT} statement.
     */
    static String selectWhere(final String table, final String idColumn, final String predicate, final String orderBy) {

        return "SELECT "
            + idColumn
            + " FROM "
            + table
            + WHERE
            + predicate
            + " ORDER BY "
            + orderBy
            + " LIMIT :"
            + LIMIT;
    }

    /**
     * Returns the statement deleting the selected keys that the test still matches.
     *
     * @param  table     the table, possibly followed by an alias
     * @param  idColumn  the key column, qualified by the alias when there is one
     * @param  predicate the test, repeated so a row that stopped matching survives
     * @return           the {@code DELETE} statement.
     */
    static String deleteWhere(final String table, final String idColumn, final String predicate) {

        return "DELETE FROM " + table + WHERE + idColumn + " IN (:" + IDS + ") AND " + predicate;
    }

    /**
     * Returns the test that a column is older than the cutoff.
     *
     * @param  column the validated column
     * @return        the test.
     */
    static String before(final String column) {

        return column + " < :" + CUTOFF;
    }
}
