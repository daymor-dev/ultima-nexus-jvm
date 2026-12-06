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
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/**
 * An [EntityStore] that survives a restart, on any engine behind a [DurableSnapshotStore].
 *
 * Rows are kept encoded, in insertion order, and replacing a row keeps its place, which is the ordering the contract
 * promises so a screen does not reshuffle. One snapshot per entity, rewritten whole on every change: a browser holds a
 * list a person scrolls, not a database, and the write stays atomic. Rows are decoded on read, so a row written by an
 * older build with fewer fields still reads.
 *
 * ```kotlin
 * val store = DurableEntityStore(IndexedDbSnapshotStore("my-app"), "Company", Company.serializer()) { it.id }
 * ```
 *
 * @param snapshots where the rows are kept.
 * @param entity the entity the rows belong to; one snapshot per entity.
 * @param serializer how a row is encoded.
 * @param json the codec; tolerant of unknown fields by default.
 * @param identity reads a row's identity.
 */
public class DurableEntityStore<T>(
    snapshots: DurableSnapshotStore,
    entity: String,
    private val serializer: KSerializer<T>,
    private val json: Json = SnapshotJson,
    private val identity: (T) -> String,
) : EntityStore<T> {

    private val held = DurableState(snapshots, "rows:$entity", ListSerializer(Row.serializer()), emptyList())

    override fun observeAll(): Flow<List<T>> = held.observe().map { rows -> rows.map(::decode) }.distinctUntilChanged()

    override fun observeById(id: String): Flow<T?> =
        held.observe().map { rows -> rows.firstOrNull { it.id == id }?.let(::decode) }.distinctUntilChanged()

    override suspend fun findAll(): List<T> = held.current().map(::decode)

    override suspend fun findById(id: String): T? = held.current().firstOrNull { it.id == id }?.let(::decode)

    override suspend fun put(value: T) {
        putAll(listOf(value))
    }

    // Replacing keeps the row's place; a new row joins the end.
    override suspend fun putAll(values: List<T>) {
        held.update { rows ->
            val merged = LinkedHashMap<String, Row>(rows.size + values.size)
            rows.forEach { merged[it.id] = it }
            values.forEach { merged[identity(it)] = encode(it) }
            merged.values.toList()
        }
    }

    override suspend fun replaceAll(values: List<T>) {
        held.update { values.map(::encode).associateBy { it.id }.values.toList() }
    }

    override suspend fun removeById(id: String) {
        held.update { rows -> rows.filterNot { it.id == id } }
    }

    override suspend fun removeAllExcept(ids: Set<String>) {
        held.update { rows -> rows.filter { it.id in ids } }
    }

    override suspend fun clear() {
        held.update { emptyList() }
    }

    private fun encode(value: T) = Row(identity(value), json.encodeToString(serializer, value))

    private fun decode(row: Row): T = json.decodeFromString(serializer, row.body)

    @Serializable private data class Row(val id: String, val body: String)
}
