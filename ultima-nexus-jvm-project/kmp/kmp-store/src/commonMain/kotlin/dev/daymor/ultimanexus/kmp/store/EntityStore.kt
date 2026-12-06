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

package dev.daymor.ultimanexus.kmp.store

import kotlinx.coroutines.flow.Flow

/**
 * The local record of one entity's rows — the seam a generated offline store is written against.
 *
 * This is the store peer of `KmpClientTransport`: generated code names this contract and never a database vendor, so
 * which engine backs it is a wiring decision rather than a regeneration. That indirection is load-bearing here rather
 * than ceremonial, because every candidate engine has a different gap in its target matrix and those gaps move between
 * releases. A generated store bound directly to a vendor would put that vendor's target list into the generated import
 * block, where losing a target becomes a code change.
 *
 * Reads are [Flow]s rather than one-shot calls because the store is the screen's source of truth: a write, or a sync
 * that pulled newer rows, has to reach a screen that is already composed, and returning a snapshot would leave it
 * showing what was true when it asked.
 *
 * Every function suspends. Some engines are asynchronous on some targets and cannot be made otherwise — the browser
 * reaches SQLite through a worker — so a blocking contract could not be implemented there at all.
 *
 * ```kotlin
 * val store: EntityStore<CompanyResponse> = InMemoryEntityStore { it.id.orEmpty() }
 *
 * store.putAll(companies)
 * store.observeAll().collect { rows -> render(rows) }
 * ```
 *
 * @param T the stored row type.
 */
public interface EntityStore<T> {

    /**
     * Observes every stored row.
     *
     * @return the rows, re-emitted whenever they change.
     */
    public fun observeAll(): Flow<List<T>>

    /**
     * Observes one row by identity.
     *
     * @param id the identity to watch.
     * @return the row, emitting `null` while it is absent.
     */
    public fun observeById(id: String): Flow<T?>

    /**
     * Reads every stored row once.
     *
     * @return the rows currently held.
     */
    public suspend fun findAll(): List<T>

    /**
     * Reads one row by identity.
     *
     * @param id the identity to read.
     * @return the row, or `null` when it is absent.
     */
    public suspend fun findById(id: String): T?

    /**
     * Inserts or replaces one row.
     *
     * @param value the row to store.
     */
    public suspend fun put(value: T)

    /**
     * Inserts or replaces many rows, leaving rows not named untouched.
     *
     * @param values the rows to store.
     */
    public suspend fun putAll(values: List<T>)

    /**
     * Makes the stored rows exactly the ones given.
     *
     * Distinct from [putAll], which only ever adds. A pull has to be able to express that a row is gone: merging the
     * server's rows in would leave a row someone else deleted visible locally forever, since nothing in the response
     * mentions it.
     *
     * @param values the rows the store should hold.
     */
    public suspend fun replaceAll(values: List<T>)

    /**
     * Removes one row by identity.
     *
     * @param id the identity to remove.
     */
    public suspend fun removeById(id: String)

    /**
     * Removes every stored row whose identity is not in [ids].
     *
     * The closing step of a progressive pull: its pages were written with [putAll] as they arrived, and only once the
     * last page is in does the engine know which rows the server no longer has.
     *
     * @param ids the identities to keep.
     */
    public suspend fun removeAllExcept(ids: Set<String>)

    /** Removes every stored row. */
    public suspend fun clear()
}
