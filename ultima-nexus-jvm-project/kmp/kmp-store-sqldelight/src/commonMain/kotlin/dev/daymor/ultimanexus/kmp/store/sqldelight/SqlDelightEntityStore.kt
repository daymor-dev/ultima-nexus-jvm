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

package dev.daymor.ultimanexus.kmp.store.sqldelight

import app.cash.sqldelight.async.coroutines.awaitAsList
import app.cash.sqldelight.async.coroutines.awaitAsOne
import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import app.cash.sqldelight.coroutines.asFlow
import dev.daymor.ultimanexus.kmp.store.EntityStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json

/**
 * An [EntityStore] that keeps its rows in SQLite through SQLDelight.
 *
 * The durable peer of the in-memory store: a screen reopened after the application was killed still shows what it
 * showed before, which is what separates an offline-capable application from one that merely caches while it runs.
 *
 * Rows are stored as their encoded form in one shared table rather than as a table per entity with a column per field.
 * The store contract is generic over the row type, so a column-per-field schema would need a migration every time a
 * build adds an entity — and the generated repository, which names no engine, could not describe one.
 *
 * ```kotlin
 * val store = SqlDelightEntityStore(
 *     database = database,
 *     entity = "Company",
 *     serializer = CompanyResponse.serializer(),
 *     identity = { it.id.orEmpty() },
 * )
 * ```
 *
 * @param T the stored row type.
 * @param database the SQLDelight database holding the rows.
 * @param entity names the rows this store owns, so one database serves many.
 * @param serializer encodes and decodes a row.
 * @param json the codec, tolerating fields the row type does not declare.
 * @param identity reads the identity a row is keyed by. Declared last so the call reads as a trailing lambda, the way
 *   the in-memory store's does.
 */
public class SqlDelightEntityStore<T>(
    private val database: StoreHandle,
    private val entity: String,
    private val serializer: KSerializer<T>,
    private val json: Json = DefaultStoreJson,
    private val identity: (T) -> String,
) : EntityStore<T> {

    private val queries
        get() = database.queries

    // The query and the JSON decode run on the default dispatcher rather than in whatever context
    // collects — on a device the collector is the main thread, and running SQL there drops frames.
    // distinctUntilChanged matters because SQLDelight notifies per table, not per entity: without
    // it, a write to one entity would re-render every entity's screen with an identical list.
    override fun observeAll(): Flow<List<T>> =
        queries
            .selectRows(entity)
            .asFlow()
            .map { query -> query.awaitAsList().map(::decode) }
            .flowOn(Dispatchers.Default)
            .distinctUntilChanged()

    override fun observeById(id: String): Flow<T?> =
        queries
            .selectRow(entity, id)
            .asFlow()
            .map { query -> query.awaitAsOneOrNull()?.let(::decode) }
            .flowOn(Dispatchers.Default)
            .distinctUntilChanged()

    override suspend fun findAll(): List<T> = queries.selectRows(entity).awaitAsList().map(::decode)

    override suspend fun findById(id: String): T? = queries.selectRow(entity, id).awaitAsOneOrNull()?.let(::decode)

    override suspend fun put(value: T) {
        putAll(listOf(value))
    }

    // One transaction, because the sequence is read before the write: two concurrent writers
    // outside a transaction would resolve the same MAX(sequence)+1 and break the ordering the
    // contract promises. Listeners are notified at commit, so observers see whole batches.
    override suspend fun putAll(values: List<T>) {
        database.inTransaction { writeRows(values) }
    }

    // The delete and the inserts commit together: outside a transaction a concurrent observer
    // sees an empty store mid-replace, and a process death between the two statements would
    // permanently empty a durable store.
    override suspend fun replaceAll(values: List<T>) {
        database.inTransaction {
            queries.deleteRows(entity)
            writeRows(values)
        }
    }

    private suspend fun writeRows(values: List<T>) {
        for (value in values) {
            val id = identity(value)
            queries.upsertRow(entity, id, json.encodeToString(serializer, value), nextSequence(id))
        }
    }

    override suspend fun removeById(id: String) {
        queries.deleteRow(entity, id)
    }

    // Ids are read inside the transaction and deleted one by one rather than with NOT IN (...):
    // a library of thousands of rows would exceed SQLite's bound-variable limit on older devices.
    override suspend fun removeAllExcept(ids: Set<String>) {
        database.inTransaction {
            for (id in queries.selectRowIds(entity).awaitAsList()) {
                if (id !in ids) {
                    queries.deleteRow(entity, id)
                }
            }
        }
    }

    override suspend fun clear() {
        queries.deleteRows(entity)
    }

    // Resolved before the write rather than inside it, because expressing "keep the position when
    // the row is known" in the statement itself needs an UPSERT, and which SQLite version a device
    // bundles is not the framework's to choose.
    private suspend fun nextSequence(id: String): Long = queries.nextRowSequence(entity, id).awaitAsOne()

    private fun decode(body: String): T = json.decodeFromString(serializer, body)
}

/**
 * The codec the SQLDelight-backed store uses when a caller supplies none.
 *
 * Tolerates fields the stored row type does not declare, so a build that removes a field can still read rows written
 * before it did. Defaults are not encoded — the same explicit decision the client's `KmpJson` makes — so a row
 * round-trips through storage byte-identically to how it travels on the wire.
 */
public val DefaultStoreJson: Json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = false
}
