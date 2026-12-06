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
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

import dev.daymor.ultimanexus.jvm.application.contract.file.FileKeyTable;

/**
 * Reads the storage keys the file tables record.
 *
 * <p>
 * The database side of a reconciliation, in the three questions it asks: which of these keys does any of these
 * tables record, does any of them record a key at all, and what are all the rows of this table. None loads a table
 * into memory: the first is bounded by the number of keys it is given, the last pages through the table.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    JdbcStoredFileReferences
 * @see    R2dbcStoredFileReferences
 * @since  0.9.0
 */
public interface StoredFileReferences {

    /**
     * Finds which of the given keys some table records.
     *
     * @param  tables the tables to look in.
     * @param  keys   the keys to look for; a bounded batch.
     * @return        the keys among {@code keys} that at least one table records.
     */
    Set<String> referenced(List<FileKeyTable> tables, Collection<String> keys);

    /**
     * Tells whether none of the tables records a key.
     *
     * @param  tables the tables to look in.
     * @return        {@code true} when no row of any table records a storage key.
     */
    boolean recordsNoKey(List<FileKeyTable> tables);

    /**
     * Reads every row of a table that records a key, a page at a time.
     *
     * @param table    the table.
     * @param consumer receives each row in turn.
     */
    void forEachRow(FileKeyTable table, Consumer<FileKeyRow> consumer);
}
