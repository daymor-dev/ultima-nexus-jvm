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
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json

/** Snapshot codec: tolerant of fields a newer build added, so a downgrade still reads what it can. */
internal val SnapshotJson: Json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
}

/**
 * One state value kept as one snapshot: replaced whole on every change, always read from storage.
 *
 * The shared core of the durable stores. A change is one atomic read-modify-write of the snapshot, so it is applied to
 * what is stored now, not to what this context saw earlier: two tabs changing the same value never lose each other's
 * change. It is encoded and written first and only then published, so an observer never sees state a reload would not
 * bring back, and a failed write leaves both the snapshot and the view as they were. A change another context makes is
 * picked up through [DurableSnapshotStore.changes].
 */
internal class DurableState<S : Any>(
    private val snapshots: DurableSnapshotStore,
    private val key: String,
    private val serializer: KSerializer<S>,
    private val empty: S,
) {

    private val state = MutableStateFlow<S?>(null)

    // Orders this context's own publications; the snapshot itself is guarded by the engine.
    private val mutex = Mutex()

    /** The state, re-emitted on every change including another context's; the first emission is the stored state. */
    fun observe(): Flow<S> = channelFlow {
        current()
        launch { snapshots.changes.filter { it == key }.collect { current() } }
        state.filterNotNull().collect { send(it) }
    }

    /** The state as stored right now. */
    suspend fun current(): S =
        mutex.withLock {
            val stored = decode(snapshots.read(key))

            state.value = stored
            stored
        }

    /** Applies [transform] to the stored state and makes the result durable; an unchanged result writes nothing. */
    suspend fun update(transform: (S) -> S) {
        mutex.withLock {
            val stored =
                snapshots.update(key) { text ->
                    val before = decode(text)
                    val changed = transform(before)

                    if (changed == before) null else SnapshotJson.encodeToString(serializer, changed)
                }
            state.value = decode(stored)
        }
    }

    private fun decode(text: String?): S = text?.let { SnapshotJson.decodeFromString(serializer, it) } ?: empty
}
