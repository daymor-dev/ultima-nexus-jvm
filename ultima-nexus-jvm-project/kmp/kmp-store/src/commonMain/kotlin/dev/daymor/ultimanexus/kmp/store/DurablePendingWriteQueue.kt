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
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer

/**
 * A [PendingWriteQueue] that survives a restart, on any engine behind a [DurableSnapshotStore].
 *
 * Honours the same contract as [InMemoryPendingWriteQueue] and the SQLDelight queue: one change per row (a create that
 * was already sent is followed by the later changes to its row) in the order the rows were first changed, coalescing by
 * [coalescedWith], the first change's base version kept, and attempts counted for the sync's retry rule. What it adds
 * is that every change is written before [enqueue] returns, so a page closed or killed right after a write still has it
 * on the next load; if the write to storage fails the call throws and the queue is unchanged.
 *
 * The queue is one snapshot per entity, which suits the browser (a queue is short). Every change is an atomic
 * read-modify-write of that snapshot inside one storage transaction, applied to what is stored at that moment, so any
 * number of tabs queueing to the same or different rows never lose one another's change, and ordering, coalescing and
 * the first change's base version hold across tabs. Observers follow other tabs' changes. When several tabs share the
 * queue exactly one drains it at a time ([exclusiveDrain]); the others skip their cycle and see the result through the
 * shared storage.
 *
 * A change whose kind only a newer build knows is kept in the snapshot but left out of [pending], so an older build's
 * sync neither fails on it nor destroys it.
 *
 * ```kotlin
 * val queue = DurablePendingWriteQueue(IndexedDbSnapshotStore("my-app"), entity = "PlayEvent")
 * val plays = PlayEventOfflineRepository(client, queue = queue, batchSize = 50)
 * ```
 *
 * @param snapshots where the queue is kept.
 * @param entity the entity whose changes this queue holds.
 */
public class DurablePendingWriteQueue(private val snapshots: DurableSnapshotStore, private val entity: String) :
    PendingWriteQueue {

    private val held =
        DurableState(snapshots, snapshotKey(entity), ListSerializer(StoredWrite.serializer()), emptyList())

    override fun observePendingCount(): Flow<Int> = observePending().map { it.size }

    override fun observePending(): Flow<List<PendingWrite>> =
        held.observe().map { writes -> writes.mapNotNull { it.toWrite() } }

    override suspend fun enqueue(write: PendingWrite) {
        val keyed = write.withIdempotencyKey()
        held.update { writes ->
            val index = writes.indexOfLast { it.matchesRow(keyed) }
            // A row of a kind only a newer build knows cannot be merged with: the newer change replaces it.
            val existing = writes.getOrNull(index)?.toWrite()

            when {
                index < 0 -> writes + StoredWrite.of(keyed)
                existing == null -> writes.replacedAt(index, listOf(StoredWrite.of(keyed)))
                else -> {
                    val replacement = existing.followedBy(keyed).map { StoredWrite.of(it) }
                    writes.replacedAt(index, replacement.take(1)) + replacement.drop(1)
                }
            }
        }
    }

    override suspend fun pending(): List<PendingWrite> = held.current().mapNotNull { it.toWrite() }

    // Matched on the change's key rather than on the whole value: the entry handed back after a failed attempt
    // carries a raised attempt count and would no longer equal the one queued, and a change edited while it was being
    // sent holds another key, so it stays when the send of the old one completes.
    override suspend fun remove(write: PendingWrite) {
        held.update { writes -> writes.filterNot { it.isNamedBy(write) } }
    }

    override suspend fun recordFailure(write: PendingWrite) {
        held.update { writes -> writes.map { if (it.isNamedBy(write)) it.copy(attempts = it.attempts + 1) else it } }
    }

    override suspend fun resetAttempts(write: PendingWrite) {
        held.update { writes -> writes.map { if (it.isNamedBy(write)) it.copy(attempts = 0) else it } }
    }

    override suspend fun markDispatched(write: PendingWrite) {
        held.update { writes -> writes.map { if (it.isNamedBy(write)) it.copy(dispatched = true) else it } }
    }

    override suspend fun clear() {
        held.update { emptyList() }
    }

    override suspend fun <T : Any> exclusiveDrain(block: suspend () -> T): T? =
        snapshots.exclusive("drain:$entity", block)

    private fun List<StoredWrite>.replacedAt(index: Int, with: List<StoredWrite>): List<StoredWrite> =
        take(index) + with + drop(index + 1)

    /** The queue's stored form; the kind stays text so a kind from a newer build survives a rewrite. */
    @Serializable
    internal data class StoredWrite(
        val entity: String,
        val id: String,
        val kind: String,
        val body: String? = null,
        val attempts: Int = 0,
        val baseVersion: String? = null,
        val idempotencyKey: String? = null,
        val dispatched: Boolean = false,
    ) {
        fun matchesRow(write: PendingWrite): Boolean = entity == write.entity && id == write.id

        fun isNamedBy(write: PendingWrite): Boolean =
            matchesRow(write) && (write.idempotencyKey == null || idempotencyKey == write.idempotencyKey)

        fun toWrite(): PendingWrite? =
            PendingWriteKind.entries
                .firstOrNull { it.name == kind }
                ?.let { PendingWrite(entity, id, it, body, attempts, baseVersion, idempotencyKey, dispatched) }

        companion object {
            fun of(write: PendingWrite) =
                StoredWrite(
                    write.entity,
                    write.id,
                    write.kind.name,
                    write.body,
                    write.attempts,
                    write.baseVersion,
                    write.idempotencyKey,
                    write.dispatched,
                )
        }
    }

    internal companion object {
        fun snapshotKey(entity: String): String = "pendingWrites:$entity"
    }
}
