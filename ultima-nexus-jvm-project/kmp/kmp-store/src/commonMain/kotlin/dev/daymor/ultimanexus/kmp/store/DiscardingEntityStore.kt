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
import kotlinx.coroutines.flow.flowOf

/**
 * A store that keeps nothing.
 *
 * What a write-only repository hands the sync engine: an entity the device appends to and never reads back has no rows
 * to hold, and the engine's pull step then returns none. Everything written is dropped and everything read is empty, so
 * no history accumulates on the device.
 *
 * ```kotlin
 * val engine = SyncEngine<Unit>(store = DiscardingEntityStore(), queue = queue, push = ::push, pull = { emptyList() })
 * ```
 *
 * @param T the row type the engine is declared over.
 */
public class DiscardingEntityStore<T> : EntityStore<T> {

    override fun observeAll(): Flow<List<T>> = flowOf(emptyList())

    override fun observeById(id: String): Flow<T?> = flowOf(null)

    override suspend fun findAll(): List<T> = emptyList()

    override suspend fun findById(id: String): T? = null

    override suspend fun put(value: T) {
        // Nothing is kept.
    }

    override suspend fun putAll(values: List<T>) {
        // Nothing is kept.
    }

    override suspend fun replaceAll(values: List<T>) {
        // Nothing is kept.
    }

    override suspend fun removeById(id: String) {
        // Nothing is kept.
    }

    override suspend fun removeAllExcept(ids: Set<String>) {
        // Nothing is kept.
    }

    override suspend fun clear() {
        // Nothing is kept.
    }
}
