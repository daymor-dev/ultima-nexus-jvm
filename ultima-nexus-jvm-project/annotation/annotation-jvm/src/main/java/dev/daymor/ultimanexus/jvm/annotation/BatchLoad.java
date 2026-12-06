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

package dev.daymor.ultimanexus.jvm.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Opt-in database ETL load for a generated CRUD entity.
 *
 * <p>
 * Presence of {@code @BatchLoad} on the spec record (or class) wires the
 * generated stack with a Spring Batch job that reads rows from a source SQL
 * {@link #query()} and saves each mapped record into the datastore, plus a
 * trigger endpoint — {@code POST /{path}/batch/load} — that launches the job
 * asynchronously and answers {@code 202 Accepted} with a {@code Location}
 * pointing at the job-status resource. No file is involved: this is the
 * canonical database-to-database migration / reprocessing case, proving the
 * batch port is source-agnostic.
 * </p>
 *
 * <p>
 * The job reads through a paging JDBC reader (so an arbitrarily large source
 * table never materializes in the heap), maps each row onto the entity's
 * generated request record by column name, and drives the entity's save use
 * case — the same validation and persistence path as a single {@code POST}. The
 * source is read from the application data source. Every component of the
 * request record needs a column, so the query selects a {@code NULL} id when
 * each loaded row should be stored under a fresh one. The entity must declare a
 * DTO topology ({@code @GenerateDto(mode = SINGLE)} or {@code SPLIT}) so there
 * is a request record to map onto.
 * </p>
 *
 * {@snippet :
 * @GenerateStack
 * @GenerateDto(mode = GenerateDtoMode.SINGLE)
 * @BatchLoad(
 *     query = "SELECT legacy_id, CAST(NULL AS uuid) AS id, name, email FROM legacy_customer",
 *     sortKey = "legacy_id",
 *     chunkSize = 500)
 * public record Customer(@Nullable UUID id, String name, String email) {}
 * }
 *
 * @author Malcolm Rozé
 * @see    BatchImport
 * @since  0.9.0
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.CLASS)
public @interface BatchLoad {

    /**
     * The source SQL query the job reads rows from.
     *
     * <p>
     * The selected columns are mapped onto the entity's generated request
     * record by name, so the {@code SELECT} list should name columns matching
     * the record's components.
     * </p>
     *
     * @return the source SQL query
     */
    String query();

    /**
     * The column the paging reader sorts by to page deterministically through
     * the source query.
     *
     * <p>
     * A paging reader needs a stable sort key to compute page boundaries. When
     * empty (the default), {@code id} is assumed.
     * </p>
     *
     * @return the sort-key column, or empty for {@code id}
     */
    String sortKey() default "";

    /**
     * The chunk size — the number of rows read, mapped, and saved in one
     * transaction before the next chunk starts.
     *
     * @return the chunk size; defaults to {@code 100}
     */
    int chunkSize() default 100;
}
