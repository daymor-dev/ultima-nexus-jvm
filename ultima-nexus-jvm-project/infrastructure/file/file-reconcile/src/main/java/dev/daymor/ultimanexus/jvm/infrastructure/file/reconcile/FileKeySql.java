/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.infrastructure.file.reconcile;

import java.util.Collection;
import java.util.Collections;

import dev.daymor.ultimanexus.jvm.application.contract.file.FileKeyTable;

/**
 * Builds the queries both readers of the file tables run.
 *
 * <p>
 * Table and column names reach the SQL text, so they are the plain identifiers {@link FileKeyTable} has already
 * checked; every value (a key, a page's last id, a limit) is bound, never concatenated.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class FileKeySql {

    /** How many rows one page of {@link StoredFileReferences#forEachRow} reads. */
    static final int PAGE_SIZE = 500;

    /** The start of a query. */
    private static final String SELECT = "SELECT ";

    /** The table clause. */
    private static final String FROM = " FROM ";

    /** The condition clause. */
    private static final String WHERE = " WHERE ";

    private FileKeySql() {

    }

    /**
     * Finds the keys among some that a table records, with positional placeholders.
     *
     * @param  table the table.
     * @param  count how many keys are asked about.
     * @return       the query.
     */
    static String referencedPositional(final FileKeyTable table, final int count) {

        return SELECT
            + table.keyColumn()
            + FROM
            + table.table()
            + WHERE
            + table.keyColumn()
            + " IN ("
            + String.join(",", Collections.nCopies(count, "?"))
            + ")";
    }

    /**
     * Finds the keys among some that a table records, with one named collection placeholder.
     *
     * @param  table the table.
     * @return       the query.
     */
    static String referencedNamed(final FileKeyTable table) {

        return SELECT + table.keyColumn() + FROM + table.table() + WHERE + table.keyColumn() + " IN (:keys)";
    }

    /**
     * Asks whether a table records any key.
     *
     * @param  table the table.
     * @return       the query; it returns one row when a key is recorded.
     */
    static String anyKey(final FileKeyTable table) {

        return "SELECT 1 FROM " + table.table() + WHERE + table.keyColumn() + " IS NOT NULL LIMIT 1";
    }

    /**
     * Reads a page of rows that record a key, in id order.
     *
     * @param  table the table.
     * @param  after whether the page follows another: it then starts after the bound {@code last} id.
     * @return       the query, with {@code :last} (when {@code after}) and {@code :limit} as named placeholders.
     */
    static String page(final FileKeyTable table, final boolean after) {

        final String owner;

        if (table.ownerColumn() == null) {

            owner = "NULL";
        } else {

            owner = table.ownerColumn();
        }
        final String lower;

        if (after) {

            lower = " AND " + table.idColumn() + " > :last";
        } else {

            lower = "";
        }
        return SELECT
            + table.idColumn()
            + ", "
            + owner
            + ", "
            + table.keyColumn()
            + FROM
            + table.table()
            + WHERE
            + table.keyColumn()
            + " IS NOT NULL"
            + lower
            + " ORDER BY "
            + table.idColumn()
            + " LIMIT :limit";
    }

    /**
     * Splits keys into the batches a query takes.
     *
     * @param  keys the keys.
     * @return      the keys, as a collection safe to hand to a query.
     */
    static Collection<String> distinct(final Collection<String> keys) {

        return keys.stream().distinct().toList();
    }
}
