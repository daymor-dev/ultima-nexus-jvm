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

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest

/** Behaviour of the queue that lets a write be accepted with no connection. */
class InMemoryPendingWriteQueueTest {

    private fun write(id: String) = PendingWrite("Row", id, PendingWriteKind.SAVE, body = null)

    @Test
    fun shouldKeepTheOrderChangesWereMadeIn() = runTest {
        val queue = InMemoryPendingWriteQueue()

        queue.enqueue(write("1"))
        queue.enqueue(write("2"))
        queue.enqueue(write("3"))

        assertEquals(listOf("1", "2", "3"), queue.pending().map { it.id })
    }

    @Test
    fun shouldCountWhatIsWaitingSoAScreenCanSayItIsSavedNotSent() = runTest {
        val queue = InMemoryPendingWriteQueue()

        queue.enqueue(write("1"))
        queue.enqueue(write("2"))

        assertEquals(2, queue.observePendingCount().first())
    }

    @Test
    fun shouldObserveTheQueuedChangesThemselvesSoAScreenCanShowThem() = runTest {
        val queue = InMemoryPendingWriteQueue()

        queue.enqueue(write("1"))
        queue.enqueue(write("2"))

        assertEquals(listOf("1", "2"), queue.observePending().first().map { it.id })
    }

    @Test
    fun shouldRemoveTheChangeEvenAfterItsAttemptCountChanged() = runTest {
        val queue = InMemoryPendingWriteQueue()
        val queued = write("1")
        queue.enqueue(queued)
        queue.recordFailure(queued)

        queue.remove(queued)

        assertEquals(
            emptyList(),
            queue.pending(),
            "the entry handed back after a failure no longer equals the one queued",
        )
    }

    @Test
    fun shouldRaiseOnlyTheFailedChangesAttemptCount() = runTest {
        val queue = InMemoryPendingWriteQueue()
        queue.enqueue(write("1"))
        queue.enqueue(write("2"))

        queue.recordFailure(write("1"))

        assertEquals(mapOf("1" to 1, "2" to 0), queue.pending().associate { it.id to it.attempts })
    }

    @Test
    fun shouldHoldNothingWhenCleared() = runTest {
        val queue = InMemoryPendingWriteQueue()
        queue.enqueue(write("1"))

        queue.clear()

        assertEquals(emptyList(), queue.pending())
    }

    @Test
    fun shouldKeepOnlyTheLatestChangeForOneRow() = runTest {
        val queue = InMemoryPendingWriteQueue()
        queue.enqueue(PendingWrite("Row", "1", PendingWriteKind.UPDATE, body = "first"))

        queue.enqueue(PendingWrite("Row", "1", PendingWriteKind.DELETE))

        assertEquals(
            listOf(PendingWriteKind.DELETE),
            queue.pending().map { it.kind },
            "the server only ever needs a row's latest intent",
        )
    }

    @Test
    fun shouldKeepAReEditedChangeInItsOriginalPlace() = runTest {
        val queue = InMemoryPendingWriteQueue()
        queue.enqueue(PendingWrite("Row", "1", PendingWriteKind.UPDATE, body = "first"))
        queue.enqueue(write("2"))

        queue.enqueue(PendingWrite("Row", "1", PendingWriteKind.UPDATE, body = "second"))

        assertEquals(
            listOf("1", "2"),
            queue.pending().map { it.id },
            "re-editing a row must not push it behind changes made after it",
        )
    }
}
