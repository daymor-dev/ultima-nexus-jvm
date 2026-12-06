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

package dev.daymor.ultimanexus.kmp.store.generated

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import dev.daymor.ultimanexus.kmp.client.KmpClientException
import dev.daymor.ultimanexus.kmp.client.KmpJson
import dev.daymor.ultimanexus.kmp.store.DEFAULT_SYNC_MAX_ATTEMPTS
import dev.daymor.ultimanexus.kmp.store.DiscardingEntityStore
import dev.daymor.ultimanexus.kmp.store.InMemoryLocalIdMap
import dev.daymor.ultimanexus.kmp.store.InMemoryPendingWriteQueue
import dev.daymor.ultimanexus.kmp.store.LocalIdMap
import dev.daymor.ultimanexus.kmp.store.PendingWrite
import dev.daymor.ultimanexus.kmp.store.PendingWriteKind
import dev.daymor.ultimanexus.kmp.store.PendingWriteQueue
import dev.daymor.ultimanexus.kmp.store.SyncEngine
import dev.daymor.ultimanexus.kmp.store.SyncInterruption
import dev.daymor.ultimanexus.kmp.store.SyncRejection
import dev.daymor.ultimanexus.kmp.store.SyncState
import dev.daymor.ultimanexus.kmp.store.newLocalId
import dev.daymor.ultimanexus.kmp.store.resolveId
import dev.daymor.ultimanexus.kmp.store.rewrite
import dev.daymor.ultimanexus.kmp.store.BatchOutcome
import dev.daymor.ultimanexus.kmp.store.DEFAULT_SYNC_BATCH_SIZE
import dev.daymor.ultimanexus.kmp.store.SyncDeferred
import dev.daymor.ultimanexus.kmp.store.batchIdempotencyKey
import dev.daymor.ultimanexus.kmp.store.toBatchOutcomes

/**
 * Queue-only offline repository for `PlayEvent`.
 *
 * The entity is written and never read back: a create is queued, durable the moment it is accepted, and
 * sent when a connection allows. Nothing is pulled and no row is kept on the device.
 *
 * Do not edit; regenerated on every build.
 */
public class PlayEventOfflineRepository(
    private val client: PlayEventClient,
    private val queue: PendingWriteQueue = InMemoryPendingWriteQueue(),
    private val ids: LocalIdMap = InMemoryLocalIdMap(),
    private val maxAttempts: Int = DEFAULT_SYNC_MAX_ATTEMPTS,
    private val batchSize: Int = DEFAULT_SYNC_BATCH_SIZE,
) {

    // The engine is the same one the full repository runs, with nothing to read and nowhere to
    // keep it, so the push, the retry ceiling and the deferral of a dependent create behave alike.
    private val engine = SyncEngine<Unit>(
        store = DiscardingEntityStore(),
        queue = queue,
        push = ::push,
        pull = { emptyList() },
        maxAttempts = maxAttempts,
        pushBatch = ::pushBatch,
        batchSize = batchSize,
    )

    public fun observePendingCount(): Flow<Int> = queue.observePendingCount()

    // A change the server will never accept as it stands (its idempotency key was already used for
    // another body) is dropped from the queue and reported here instead of retried; the user's work is
    // in the rejection, to queue again under a new key or to give up.
    public val rejections: StateFlow<List<SyncRejection>> = engine.rejections

    public suspend fun retryRejected(rejection: SyncRejection) {
        engine.retryRejected(rejection)
    }

    public fun dismissRejection(rejection: SyncRejection) {
        engine.dismissRejection(rejection)
    }

    // The change is durable the moment it is queued. The identity it is queued under is returned,
    // so a later write can name the row before the server has seen it.
    public suspend fun save(value: PlayEventRequest, id: String = newLocalId()): String {
        ids.expect(id)
        queue.enqueue(
            PendingWrite(
                entity = "PlayEvent",
                id = id,
                kind = PendingWriteKind.SAVE,
                body = KmpJson.encodeToString(value),
            ),
        )
        return id
    }

    // The server's identity for a row created here, or the given one when it needs no
    // translation; a screen holding the identity save returned asks this after a sync.
    public suspend fun resolveId(id: String): String = ids.resolveId(id)

    public suspend fun sync(): SyncState = engine.sync()

    // Dropping the queue is dropping the data: a queued row is the only copy until it is sent.
    // Sign-out and account-switch are the callers.
    public suspend fun forgetLocalData() {
        queue.clear()
        ids.clear()
        engine.clearConflicts()
    }

    // Resolving a change the server kept refusing is the user's decision, so both outcomes
    // are exposed rather than decided here: discarding gives that work up, retrying is for
    // a refusal whose cause has since been fixed.
    public suspend fun discardStuck() {
        engine.discardStuck()
    }

    public suspend fun retryStuck() {
        engine.retryStuck()
    }

    // Adapting the transport failure keeps the message the server sent — the part a screen
    // can show — while the cause keeps the stack trace for a log.
    private suspend fun push(write: PendingWrite) {
        try {
            when (write.kind) {
                PendingWriteKind.SAVE -> {
                    val created = client.save(decodeBody(write), idempotencyKey = write.idempotencyKey)
                    created?.id?.let { ids.resolve(write.id, it) }
                }
                // Never queued: the entity does not expose the operation, or only creates are queued.
                else -> Unit
            }
        } catch (failure: KmpClientException) {
            throw SyncInterruption(failure.message, failure)
        }
    }

    // Rewritten first: a body may name a row created on this device, whose local identity the
    // server has never heard of. The rewrite swaps in the identity the server gave it, or
    // defers the write while that create is still waiting in a queue.
    private suspend fun decodeBody(write: PendingWrite): PlayEventRequest =
        KmpJson.decodeFromString(ids.rewrite(write.body.orEmpty()))

    // The creates go in one request, each named by the identity it was queued under, so the answer
    // says which server identity belongs to which of them whatever order it reports them in. A
    // create whose body names a row created here and not yet sent stays behind: that row may be
    // earlier in this very batch, and the server cannot translate a local identity. The batch ends
    // before it and the engine sends it with the next one, by when its dependency has an identity.
    private suspend fun pushBatch(writes: List<PendingWrite>): List<BatchOutcome> {
        val sendable = ArrayList<PendingWrite>()
        val bodies = ArrayList<PlayEventRequest>()
        for (write in writes) {
            try {
                bodies.add(decodeBody(write))
            } catch (deferred: SyncDeferred) {
                break
            }
            sendable.add(write)
        }
        if (sendable.isEmpty()) {
            return emptyList()
        }
        try {
            val key = batchIdempotencyKey(sendable)
            val result = client.saveAll(bodies, sendable.map { it.id }, idempotencyKey = key)
            return result.toBatchOutcomes(sendable) { write, serverId ->
                serverId?.let { ids.resolve(write.id, it) }
            }
        } catch (failure: KmpClientException) {
            throw SyncInterruption(failure.message, failure)
        }
    }
}
