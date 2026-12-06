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
import dev.daymor.ultimanexus.kmp.store.PendingWrite
import dev.daymor.ultimanexus.kmp.store.PendingWriteKind
import dev.daymor.ultimanexus.kmp.store.PendingWriteQueue
import dev.daymor.ultimanexus.kmp.store.followedBy
import dev.daymor.ultimanexus.kmp.store.withIdempotencyKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

/**
 * A [PendingWriteQueue] that keeps its changes in SQLite through SQLDelight.
 *
 * This is the half that makes offline writing trustworthy. An in-memory queue loses everything the moment the
 * application is killed, so an edit made on a train would vanish before it was ever sent; a durable queue survives to
 * be pushed on the next launch.
 *
 * Order is preserved by an explicit sequence column rather than by insertion order, which SQLite does not promise.
 * Coalescing comes from the table's `(entity, id)` primary key: a second change to a row replaces the queued one while
 * the sequence lookup keeps its original position — exactly the two rules the contract asks every implementation to
 * share.
 *
 * ```kotlin
 * val queue = SqlDelightPendingWriteQueue(database, entity = "Company")
 * ```
 *
 * @param database the SQLDelight database holding the queue.
 * @param entity names the changes this queue owns, so one database serves many.
 */
public class SqlDelightPendingWriteQueue(private val database: StoreHandle, private val entity: String) :
    PendingWriteQueue {

    private val queries
        get() = database.queries

    // Counted off the collector's context and de-duplicated for the same reasons the store's
    // observers are: the collector is the main thread on a device, and SQLDelight notifies per
    // table, so another entity's write would otherwise re-emit an unchanged count.
    override fun observePendingCount(): Flow<Int> =
        queries
            .countPending(entity)
            .asFlow()
            .map { query -> query.awaitAsOne().toInt() }
            .flowOn(Dispatchers.Default)
            .distinctUntilChanged()

    // De-duplicated because SQLDelight notifies per table, and another entity's write would otherwise
    // re-emit an unchanged queue.
    override fun observePending(): Flow<List<PendingWrite>> =
        queries
            .selectPending(entity, ::toRow)
            .asFlow()
            .map { query -> query.awaitAsList().mapNotNull { it.write } }
            .flowOn(Dispatchers.Default)
            .distinctUntilChanged()

    // One transaction, because the sequence is read before the write: two concurrent enqueues
    // outside a transaction would resolve the same MAX(sequence)+1 and drain out of order. The
    // row's last queued change is read inside it too, because the merge (a create stays a create
    // when it is edited, a create and its delete cancel out, a create that was already sent is left
    // alone and the edit is queued behind it) is decided by what is already queued.
    override suspend fun enqueue(write: PendingWrite) {
        val keyed = write.withIdempotencyKey()
        database.inTransaction {
            val tail = queries.selectPendingTail(entity, keyed.id, ::toRow).awaitAsOneOrNull()
            val replacement = tail?.write?.followedBy(keyed) ?: listOf(keyed)

            if (tail != null) {
                queries.deleteEntry(entity, tail.entryKey)
            }
            replacement.forEachIndexed { position, merged ->
                val sequence =
                    if (tail != null && position == 0) tail.sequence
                    else queries.nextPendingSequence(entity).awaitAsOne()
                store(merged, sequence)
            }
        }
    }

    private suspend fun store(write: PendingWrite, sequence: Long) {
        queries.upsertEntry(
            entity = entity,
            entryKey = checkNotNull(write.idempotencyKey) { "A queued change always holds a key" },
            id = write.id,
            kind = write.kind.name,
            body = write.body,
            attempts = write.attempts.toLong(),
            baseVersion = write.baseVersion,
            dispatched = if (write.dispatched) 1L else 0L,
            sequence = sequence,
        )
    }

    // A kind only a newer build knows is skipped rather than decoded: the queue is durable, so one
    // such row would otherwise fail every future sync unrecoverably. The row-level mirror of the
    // codec's ignoreUnknownKeys.
    override suspend fun pending(): List<PendingWrite> =
        queries.selectPending(entity, ::toRow).awaitAsList().mapNotNull { it.write }

    private fun toRow(
        entity: String,
        id: String,
        kind: String,
        body: String?,
        attempts: Long,
        baseVersion: String?,
        entryKey: String,
        dispatched: Long,
        sequence: Long,
    ): QueuedRow {
        val known =
            PendingWriteKind.entries.firstOrNull { it.name == kind } ?: return QueuedRow(null, entryKey, sequence)
        return QueuedRow(
            PendingWrite(
                entity = entity,
                id = id,
                kind = known,
                body = body,
                attempts = attempts.toInt(),
                baseVersion = baseVersion,
                idempotencyKey = entryKey,
                dispatched = dispatched != 0L,
            ),
            entryKey,
            sequence,
        )
    }

    // The query mapper cannot return null, so a row of an unknown kind travels as an empty wrapper.
    private class QueuedRow(val write: PendingWrite?, val entryKey: String, val sequence: Long)

    // Named by the key when the caller holds one, so a change edited while it was being sent is not removed with the
    // old one; a caller that never read the change back from the queue names the row's changes instead.
    override suspend fun remove(write: PendingWrite) {
        database.inTransaction {
            val key = write.idempotencyKey
            if (key == null) queries.deleteEntriesOfRow(entity, write.id) else queries.deleteEntry(entity, key)
        }
    }

    override suspend fun recordFailure(write: PendingWrite) {
        val key = write.idempotencyKey
        if (key == null) queries.raiseAttemptsOfRow(entity, write.id) else queries.raiseAttempts(entity, key)
    }

    override suspend fun resetAttempts(write: PendingWrite) {
        val key = write.idempotencyKey
        if (key == null) queries.resetAttemptsOfRow(entity, write.id) else queries.resetAttempts(entity, key)
    }

    override suspend fun markDispatched(write: PendingWrite) {
        val key = write.idempotencyKey
        if (key == null) queries.markDispatchedOfRow(entity, write.id) else queries.markDispatched(entity, key)
    }

    override suspend fun clear() {
        database.inTransaction { queries.deleteAllEntries(entity) }
    }
}
