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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * An [EntityStore] holding its rows in memory.
 *
 * This is the store every target has, which is what lets the generated code be written against the contract before any
 * engine is wired in: a build with no database dependency still gets working offline reads, observable writes and a
 * queue, and swapping in a persistent backend changes the wiring rather than the generated source.
 *
 * Rows are kept in insertion order, so what a screen renders does not reshuffle when an unrelated row is replaced.
 *
 * Not durable across restarts, by definition. Use it as the default, as a test double, and on any target whose
 * persistent driver is not yet solid.
 *
 * ```kotlin
 * val store = InMemoryEntityStore<CompanyEntity> { it.id.orEmpty() }
 *
 * store.put(company)
 * val rows = store.findAll()
 * ```
 *
 * @param T the stored row type.
 * @param identity reads the identity a row is keyed by.
 */
public class InMemoryEntityStore<T>(private val identity: (T) -> String) : EntityStore<T> {

    private val rows = MutableStateFlow<Map<String, T>>(emptyMap())

    // Writes are serialised because a read-modify-write over the map is not atomic on its own,
    // and two coroutines putting different rows at once would otherwise lose one of them.
    private val mutex = Mutex()

    override fun observeAll(): Flow<List<T>> = rows.map { it.values.toList() }

    override fun observeById(id: String): Flow<T?> = rows.map { it[id] }

    override suspend fun findAll(): List<T> = rows.value.values.toList()

    override suspend fun findById(id: String): T? = rows.value[id]

    override suspend fun put(value: T) {
        putAll(listOf(value))
    }

    override suspend fun putAll(values: List<T>) {
        mutex.withLock { rows.value = rows.value.toMutableMap().apply { values.forEach { put(identity(it), it) } } }
    }

    override suspend fun replaceAll(values: List<T>) {
        mutex.withLock { rows.value = values.associateBy(identity) }
    }

    override suspend fun removeById(id: String) {
        mutex.withLock { rows.value = rows.value.filterKeys { it != id } }
    }

    override suspend fun removeAllExcept(ids: Set<String>) {
        mutex.withLock { rows.value = rows.value.filterKeys { it in ids } }
    }

    override suspend fun clear() {
        mutex.withLock { rows.value = emptyMap() }
    }
}
