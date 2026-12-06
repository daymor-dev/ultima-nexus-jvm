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

package dev.daymor.ultimanexus.jvm.application.contract.file;

import java.util.Objects;
import java.util.regex.Pattern;

import org.jspecify.annotations.Nullable;

/**
 * A database table that holds the storage keys of stored files.
 *
 * <p>
 * Names the table and the columns a reconciliation reads: the row's identity, the owner it belongs to (absent for
 * a table that is not owned, such as the ledger of shared objects) and the storage key. The framework generates
 * these from the attachment it generated the table for, never from a request, and every name is checked to be a
 * plain SQL identifier because it is concatenated into a query.
 * </p>
 *
 * @param  table       the table name.
 * @param  idColumn    the column holding the row's identity.
 * @param  ownerColumn the column holding the owner's identity, or {@code null} when the rows have no owner.
 * @param  keyColumn   the column holding the storage key; a row whose key is {@code null} refers to no object.
 * @author             Malcolm Rozé
 * @see                AttachmentFileTables
 * @since              0.9.0
 */
public record FileKeyTable(String table, String idColumn, @Nullable String ownerColumn, String keyColumn) {

    /** What a table or column name may be: a plain, unquoted SQL identifier. */
    private static final Pattern IDENTIFIER = Pattern.compile("[A-Za-z_][A-Za-z0-9_]{0,62}");

    /**
     * Canonical constructor enforcing plain identifiers.
     *
     * @param table       the table name.
     * @param idColumn    the identity column.
     * @param ownerColumn the owner column, or {@code null}.
     * @param keyColumn   the storage-key column.
     */
    public FileKeyTable {

        requireIdentifier(table, "table");
        requireIdentifier(idColumn, "idColumn");
        requireIdentifier(keyColumn, "keyColumn");

        if (ownerColumn != null) {

            requireIdentifier(ownerColumn, "ownerColumn");
        }
    }

    private static void requireIdentifier(final String name, final String what) {

        if (!IDENTIFIER.matcher(Objects.requireNonNull(name, what)).matches()) {

            throw new IllegalArgumentException(what + " must be a plain SQL identifier, not: " + name);
        }
    }
}
