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

package dev.daymor.ultimanexus.kmp.store.sqldelight

import app.cash.sqldelight.async.coroutines.awaitAsList
import dev.daymor.ultimanexus.kmp.store.LocalIdMap

/**
 * A [LocalIdMap] that keeps its answers in SQLite through SQLDelight.
 *
 * The durable half of offline creates: a write queued behind a create names the row by an identity only this device
 * knows, and the answer to "which row on the server is that?" has to outlive a restart exactly as long as the queue
 * holding the dependent write does. Pair it with [SqlDelightPendingWriteQueue].
 *
 * One map serves every entity on the database, because a write for one entity names a row of another (a playlist entry
 * names its playlist).
 *
 * ```kotlin
 * val ids = SqlDelightLocalIdMap(database)
 * val queue = SqlDelightPendingWriteQueue(database, "Playlist")
 * val playlists = PlaylistOfflineRepository(client, queue = queue, ids = ids)
 * ```
 *
 * @param database the SQLDelight database holding the map.
 */
public class SqlDelightLocalIdMap(private val database: StoreHandle) : LocalIdMap {

    private val queries
        get() = database.queries

    override suspend fun expect(localId: String) {
        database.inTransaction { queries.expectLocalIdentity(localId) }
    }

    override suspend fun resolve(localId: String, serverId: String) {
        database.inTransaction { queries.resolveLocalIdentity(localId, serverId) }
    }

    override suspend fun entries(): Map<String, String?> =
        queries.selectLocalIdentities().awaitAsList().associate { it.localId to it.serverId }

    override suspend fun clear() {
        database.inTransaction { queries.deleteLocalIdentities() }
    }
}
