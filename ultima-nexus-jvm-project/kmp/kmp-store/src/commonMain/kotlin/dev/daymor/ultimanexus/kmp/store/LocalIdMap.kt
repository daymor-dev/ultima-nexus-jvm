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

package dev.daymor.ultimanexus.kmp.store

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Remembers which server identity a row created offline received.
 *
 * A row made with no connection is queued under an identity the device minted ([newLocalId]); the server assigns its
 * own when the create finally arrives. Until then a later queued write can only name the row by the local identity — an
 * entry in a playlist created on the same flight, a tag linked to a track — and that identity means nothing to the
 * server. This map is what turns it into the real one at the moment the later write is sent.
 *
 * Remapping happens when a write is *pushed*, not when it is queued. A queued body is stored once and never rewritten,
 * so a restart between the create and the dependent write loses nothing as long as the map itself is durable, and one
 * map shared by several repositories lets an entry queued in one repository reference a playlist queued in another.
 *
 * A local identity is in one of two states: *awaiting* (the create was queued and has not reached the server) or
 * *resolved* (the server answered with the real identity). A write that references an awaiting identity cannot be sent
 * yet, so the engine postpones it, without counting a failed attempt, until the create has been pushed.
 *
 * ```kotlin
 * val ids = InMemoryLocalIdMap()
 * val playlists = PlaylistOfflineRepository(client, ids = ids)
 * val entries = PlaylistEntryOfflineRepository(client, ids = ids)
 * ```
 */
public interface LocalIdMap {

    /**
     * Records that a create was queued under [localId] and has not reached the server.
     *
     * @param localId the identity the device minted.
     */
    public suspend fun expect(localId: String)

    /**
     * Records the identity the server gave a row created under [localId].
     *
     * @param localId the identity the device minted.
     * @param serverId the identity the server assigned.
     */
    public suspend fun resolve(localId: String, serverId: String)

    /**
     * Reads every known local identity.
     *
     * @return each local identity with the server identity it resolved to, or `null` while it is still awaiting.
     */
    public suspend fun entries(): Map<String, String?>

    /** Forgets every identity, as when the signed-in account changes. */
    public suspend fun clear()
}

/**
 * Reads the server identity a local identity resolved to.
 *
 * @param localId the identity to look up.
 * @return the server identity, or `null` when the identity is unknown or its create is still awaiting.
 */
public suspend fun LocalIdMap.serverIdOf(localId: String): String? = entries()[localId]

/**
 * Translates an identity into the one the server knows.
 *
 * @param id a local or server identity.
 * @return the server identity a resolved local identity maps to, otherwise [id] itself.
 */
public suspend fun LocalIdMap.resolveId(id: String): String = serverIdOf(id) ?: id

/**
 * Translates the identity a queued write targets, postponing the write while its create is still awaiting.
 *
 * @param id the identity the queued write targets.
 * @return the server identity to address, or [id] when it was never a local one.
 * @throws SyncDeferred when the identity belongs to a create that has not reached the server.
 */
public suspend fun LocalIdMap.targetOf(id: String): String {
    val known = entries()

    if (known.containsKey(id) && known[id] == null) {
        throw SyncDeferred("Waiting for the create of $id to reach the server")
    }
    return known[id] ?: id
}

/**
 * A snapshot of the identities the server has answered, as a function from any identity to the one the server knows.
 *
 * Taken once so a reader that translates many identities (the ends of every queued link) asks the map once.
 *
 * @return the function; an identity with no answer maps to itself.
 */
public suspend fun LocalIdMap.resolver(): (String) -> String {
    val known = entries()
    return { id -> known[id] ?: id }
}

/**
 * Rewrites every local identity in a queued body to the server identity it resolved to.
 *
 * Matches an identity as a whole JSON string (`"…"`), so a local identity is never replaced inside a longer value.
 *
 * @param body the encoded body of a queued write.
 * @return the body with each resolved local identity replaced.
 * @throws SyncDeferred when the body references a create that has not reached the server.
 */
public suspend fun LocalIdMap.rewrite(body: String): String {
    var rewritten = body

    for ((localId, serverId) in entries()) {
        val quoted = "\"$localId\""

        if (!rewritten.contains(quoted)) {
            continue
        }
        if (serverId == null) {
            throw SyncDeferred("Waiting for the create of $localId to reach the server")
        }
        rewritten = rewritten.replace(quoted, "\"$serverId\"")
    }
    return rewritten
}

/**
 * A [LocalIdMap] held in memory.
 *
 * Not durable: after a restart a queue that still holds writes naming a local identity has lost the answer for it. Pair
 * a durable queue with a durable map (`SqlDelightLocalIdMap`).
 *
 * ```kotlin
 * val ids = InMemoryLocalIdMap()
 * ```
 */
public class InMemoryLocalIdMap : LocalIdMap {

    private val known = LinkedHashMap<String, String?>()

    private val mutex = Mutex()

    override suspend fun expect(localId: String) {
        mutex.withLock { if (!known.containsKey(localId)) known[localId] = null }
    }

    override suspend fun resolve(localId: String, serverId: String) {
        mutex.withLock { known[localId] = serverId }
    }

    override suspend fun entries(): Map<String, String?> = mutex.withLock { LinkedHashMap(known) }

    override suspend fun clear() {
        mutex.withLock { known.clear() }
    }
}
