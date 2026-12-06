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

import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.nullable
import kotlinx.serialization.builtins.serializer

/**
 * A [LocalIdMap] that survives a restart, on any engine behind a [DurableSnapshotStore].
 *
 * A row created offline is known by a local identity until its create reaches the server; the answer must outlive the
 * page, or a change queued against the row could no longer be pointed at what the server made. The map is one snapshot,
 * rewritten whole on every change, and keeps the order identities were first expected in.
 *
 * ```kotlin
 * val ids = DurableLocalIdMap(IndexedDbSnapshotStore("my-app"))
 * ```
 *
 * @param snapshots where the map is kept.
 */
public class DurableLocalIdMap(snapshots: DurableSnapshotStore) : LocalIdMap {

    private val held =
        DurableState(
            snapshots,
            SNAPSHOT_KEY,
            MapSerializer(String.serializer(), String.serializer().nullable),
            emptyMap(),
        )

    // Expecting twice must not forget an answer, as in the other implementations.
    override suspend fun expect(localId: String) {
        held.update { known -> if (localId in known) known else known + (localId to null) }
    }

    override suspend fun resolve(localId: String, serverId: String) {
        held.update { known -> known + (localId to serverId) }
    }

    override suspend fun entries(): Map<String, String?> = held.current()

    override suspend fun clear() {
        held.update { emptyMap() }
    }

    private companion object {
        const val SNAPSHOT_KEY = "localIds"
    }
}
