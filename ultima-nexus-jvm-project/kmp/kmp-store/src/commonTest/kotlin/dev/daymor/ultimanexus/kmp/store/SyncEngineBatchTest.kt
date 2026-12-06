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

import dev.daymor.ultimanexus.kmp.client.KmpClientException
import dev.daymor.ultimanexus.kmp.client.KmpFailure
import dev.daymor.ultimanexus.kmp.client.KmpFailureKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

/** How the engine groups consecutive queued creates into batches, and what it does with each answer. */
class SyncEngineBatchTest {

    private data class Row(val id: String)

    private val refused = KmpFailure(KmpFailureKind.INVALID, "refused")

    private fun write(id: String, kind: PendingWriteKind = PendingWriteKind.SAVE) =
        PendingWrite(entity = "Row", id = id, kind = kind)

    private suspend fun queueOf(vararg writes: PendingWrite) =
        InMemoryPendingWriteQueue().also { queue -> writes.forEach { queue.enqueue(it) } }

    private fun engine(
        queue: PendingWriteQueue,
        push: suspend (PendingWrite) -> Unit = {},
        pushBatch: (suspend (List<PendingWrite>) -> List<BatchOutcome>)? = null,
        batchSize: Int = DEFAULT_SYNC_BATCH_SIZE,
    ) =
        SyncEngine<Row>(
            store = InMemoryEntityStore { it.id },
            queue = queue,
            push = push,
            pull = { emptyList() },
            pushBatch = pushBatch,
            batchSize = batchSize,
        )

    @Test
    fun shouldSendConsecutiveCreatesTogetherAndEmptyTheQueue() = runTest {
        val batches = mutableListOf<List<String>>()
        val queue = queueOf(write("1"), write("2"), write("3"))

        val state =
            engine(
                    queue,
                    pushBatch = { writes ->
                        batches.add(writes.map { it.id })
                        writes.map { BatchOutcome.Accepted }
                    },
                )
                .sync()

        assertEquals(listOf(listOf("1", "2", "3")), batches)
        assertEquals(SyncState.Synced, state)
        assertEquals(emptyList(), queue.pending())
    }

    @Test
    fun shouldPushOneByOneWhenNoBatchStepWasGiven() = runTest {
        val pushed = mutableListOf<String>()
        val queue = queueOf(write("1"), write("2"))

        engine(queue, push = { pushed.add(it.id) }).sync()

        assertEquals(listOf("1", "2"), pushed)
    }

    @Test
    fun shouldBreakARunAtAnUpdateBecauseItCarriesAVersionOfItsOwn() = runTest {
        val batches = mutableListOf<List<String>>()
        val singles = mutableListOf<String>()
        val queue = queueOf(write("1"), write("2"), write("u", PendingWriteKind.UPDATE), write("3"), write("4"))

        engine(
                queue,
                push = { singles.add(it.id) },
                pushBatch = { writes ->
                    batches.add(writes.map { it.id })
                    writes.map { BatchOutcome.Accepted }
                },
            )
            .sync()

        assertEquals(listOf(listOf("1", "2"), listOf("3", "4")), batches)
        assertEquals(listOf("u"), singles)
    }

    @Test
    fun shouldNotBatchALoneCreate() = runTest {
        val singles = mutableListOf<String>()
        val queue = queueOf(write("1"))

        engine(queue, push = { singles.add(it.id) }, pushBatch = { error("a lone create is not a batch") }).sync()

        assertEquals(listOf("1"), singles)
    }

    @Test
    fun shouldCutRunsAtTheBatchSize() = runTest {
        val sizes = mutableListOf<Int>()
        val queue = queueOf(write("1"), write("2"), write("3"), write("4"), write("5"))

        engine(
                queue,
                batchSize = 2,
                pushBatch = { writes ->
                    sizes.add(writes.size)
                    writes.map { BatchOutcome.Accepted }
                },
            )
            .sync()

        assertEquals(listOf(2, 2), sizes, "the fifth create is alone and goes through the single push")
        assertEquals(emptyList(), queue.pending())
    }

    @Test
    fun shouldKeepARejectedCreateQueuedWithAnAttemptAndRemoveItsNeighbours() = runTest {
        val queue = queueOf(write("1"), write("2"), write("3"))

        val state =
            engine(
                    queue,
                    pushBatch = { writes ->
                        writes.map { if (it.id == "2") BatchOutcome.Rejected(refused) else BatchOutcome.Accepted }
                    },
                )
                .sync()

        assertEquals(listOf("2"), queue.pending().map { it.id })
        assertEquals(1, queue.pending().single().attempts)
        assertIs<SyncState.Failed>(state)
        assertEquals(refused, state.failure)
    }

    @Test
    fun shouldContinueWithTheRemainderWhenTheStepAnswersForOnlyAPrefix() = runTest {
        val batches = mutableListOf<List<String>>()
        val queue = queueOf(write("1"), write("2"), write("3"))

        engine(
                queue,
                pushBatch = { writes ->
                    batches.add(writes.map { it.id })
                    writes.take(1).map { BatchOutcome.Accepted }
                },
            )
            .sync()

        assertEquals(listOf(listOf("1", "2", "3"), listOf("2", "3")), batches, "the last create is alone: no batch")
        assertEquals(emptyList(), queue.pending())
    }

    @Test
    fun shouldSkipOnlyTheFirstCreateWhenTheStepCannotSendIt() = runTest {
        val batches = mutableListOf<List<String>>()
        val queue = queueOf(write("1"), write("2"), write("3"))

        val state =
            engine(
                    queue,
                    pushBatch = { writes ->
                        batches.add(writes.map { it.id })
                        if (writes.first().id == "1") emptyList() else writes.map { BatchOutcome.Accepted }
                    },
                )
                .sync()

        assertEquals(listOf(listOf("1", "2", "3"), listOf("2", "3")), batches)
        assertEquals(listOf("1"), queue.pending().map { it.id })
        assertEquals(0, queue.pending().single().attempts, "waiting is not an attempt")
        assertEquals(SyncState.Pending(1, 0), state)
    }

    @Test
    fun shouldCountOneAttemptForEveryCreateWhenTheWholeRequestFails() = runTest {
        val queue = queueOf(write("1"), write("2"))

        val state = engine(queue, pushBatch = { throw KmpClientException("offline") }).sync()

        assertEquals(listOf(1, 1), queue.pending().map { it.attempts })
        assertIs<SyncState.Failed>(state)
    }

    @Test
    fun shouldStopRetryingABatchedCreateAfterTheAttemptCeiling() = runTest {
        val queue = queueOf(write("1"), write("2"))
        val engine = engine(queue, pushBatch = { writes -> writes.map { BatchOutcome.Rejected(refused) } })

        repeat(3) { engine.sync() }
        val state = engine.sync()

        assertEquals(SyncState.Pending(0, 2), state, "both creates are reported as given up, not retried forever")
        assertTrue(queue.pending().all { it.attempts >= 3 })
    }

    @Test
    fun shouldNotTreatARefusedLinkAsAVersionConflict() = runTest {
        val link = linkWrite("Row", PendingWriteKind.LINK, "tags", "a", "b")
        val queue = queueOf(link)
        val conflict =
            KmpClientException("conflict", failure = KmpFailure(KmpFailureKind.CONFLICT, "409"), status = 409)

        val engine = engine(queue, push = { throw conflict })
        val state = engine.sync()

        assertIs<SyncState.Failed>(state, "there is no row version to lose: the link stays queued and is retried")
        assertEquals(emptyList(), engine.conflicts.value)
        assertEquals(1, queue.pending().single().attempts)
    }

    @Test
    fun shouldNotConsumeAttemptsWhenTheBatchRequestCouldNotReachTheServer() = runTest {
        val queue = queueOf(write("1"), write("2"))
        val engine =
            engine(
                queue,
                pushBatch = { throw KmpClientException("offline", KmpFailure(KmpFailureKind.OFFLINE, "no route")) },
            )

        repeat(5) { engine.sync() }

        assertEquals(listOf(0, 0), queue.pending().map { it.attempts })
    }

    @Test
    fun shouldNotConsumeAnAttemptForARejectionThatIsTransient() = runTest {
        val queue = queueOf(write("1"), write("2"))
        val unavailable = KmpFailure(KmpFailureKind.SERVER_ERROR, "unavailable")
        val engine = engine(queue, pushBatch = { writes -> writes.map { BatchOutcome.Rejected(unavailable) } })

        engine.sync()

        assertEquals(listOf(0, 0), queue.pending().map { it.attempts })
    }
}
