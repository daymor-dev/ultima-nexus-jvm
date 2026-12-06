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

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlinx.coroutines.test.runTest

/**
 * What every queue does about a write that was already sent: a create that may have reached the server is never merged
 * with a later edit, and a send that completes removes the write it sent and nothing else.
 */
abstract class PendingWriteDispatchContract {

    /** A fresh, empty queue; every call returns a distinct one. */
    protected abstract fun newQueue(): PendingWriteQueue

    private fun write(id: String, kind: PendingWriteKind, body: String? = "b-$id") = PendingWrite("Row", id, kind, body)

    @Test
    fun shouldStartEveryWriteUndispatched() = runTest {
        val queue = newQueue()

        queue.enqueue(write("1", PendingWriteKind.SAVE))

        assertEquals(false, queue.pending().single().dispatched)
    }

    @Test
    fun shouldRememberThatAWriteWasDispatched() = runTest {
        val queue = newQueue()
        queue.enqueue(write("1", PendingWriteKind.SAVE))
        queue.enqueue(write("2", PendingWriteKind.SAVE))

        queue.markDispatched(queue.pending().first())

        assertEquals(listOf(true, false), queue.pending().map { it.dispatched })
    }

    @Test
    fun shouldMergeAnEditIntoACreateThatWasNeverSent() = runTest {
        val queue = newQueue()
        queue.enqueue(write("1", PendingWriteKind.SAVE, "first"))

        queue.enqueue(write("1", PendingWriteKind.UPDATE, "edited"))

        val held = queue.pending().single()
        assertEquals(PendingWriteKind.SAVE, held.kind)
        assertEquals("edited", held.body)
    }

    @Test
    fun shouldQueueAnEditBehindACreateThatWasAlreadySentInsteadOfMergingIt() = runTest {
        val queue = newQueue()
        queue.enqueue(write("1", PendingWriteKind.SAVE, "first"))
        val create = queue.pending().single()
        queue.markDispatched(create)

        queue.enqueue(write("1", PendingWriteKind.UPDATE, "edited"))

        val held = queue.pending()
        assertEquals(listOf(PendingWriteKind.SAVE, PendingWriteKind.UPDATE), held.map { it.kind })
        assertEquals(listOf("first", "edited"), held.map { it.body })
        assertEquals(create.idempotencyKey, held.first().idempotencyKey, "a retry of the create must carry its own key")
        assertNotEquals(held.first().idempotencyKey, held.last().idempotencyKey, "the edit is a write of its own")
    }

    @Test
    fun shouldKeepACreateThatWasAlreadySentWhenTheRowIsDeletedBeforeTheAnswerCame() = runTest {
        val queue = newQueue()
        queue.enqueue(write("1", PendingWriteKind.SAVE, "first"))
        queue.markDispatched(queue.pending().single())

        queue.enqueue(write("1", PendingWriteKind.DELETE, null))

        assertEquals(
            listOf(PendingWriteKind.SAVE, PendingWriteKind.DELETE),
            queue.pending().map { it.kind },
            "the server may hold the row, so the delete must still reach it",
        )
    }

    @Test
    fun shouldKeepMergingFurtherEditsIntoTheEditQueuedBehindTheSentCreate() = runTest {
        val queue = newQueue()
        queue.enqueue(write("1", PendingWriteKind.SAVE, "first"))
        queue.markDispatched(queue.pending().single())
        queue.enqueue(write("2", PendingWriteKind.SAVE, "other"))
        queue.enqueue(write("1", PendingWriteKind.UPDATE, "edit-1"))

        queue.enqueue(write("1", PendingWriteKind.UPDATE, "edit-2"))

        assertEquals(listOf("first", "other", "edit-2"), queue.pending().map { it.body })
    }

    @Test
    fun shouldKeepAWriteEditedWhileItWasBeingSentWhenTheSendCompletes() = runTest {
        val queue = newQueue()
        queue.enqueue(write("1", PendingWriteKind.UPDATE, "sent"))
        val inFlight = queue.pending().single()
        queue.markDispatched(inFlight)
        queue.enqueue(write("1", PendingWriteKind.UPDATE, "edited meanwhile"))

        queue.remove(inFlight)

        assertEquals(listOf("edited meanwhile"), queue.pending().map { it.body }, "the edit must not be lost")
    }

    @Test
    fun shouldRemoveOnlyTheCreateWhenItsSendCompletesAfterAnEditWasQueuedBehindIt() = runTest {
        val queue = newQueue()
        queue.enqueue(write("1", PendingWriteKind.SAVE, "first"))
        val create = queue.pending().single()
        queue.markDispatched(create)
        queue.enqueue(write("1", PendingWriteKind.UPDATE, "edited"))

        queue.remove(create)

        assertEquals(listOf(PendingWriteKind.UPDATE), queue.pending().map { it.kind })
    }

    @Test
    fun shouldCountAFailureAndResetAttemptsOnlyForTheNamedWrite() = runTest {
        val queue = newQueue()
        queue.enqueue(write("1", PendingWriteKind.SAVE))
        queue.markDispatched(queue.pending().single())
        queue.enqueue(write("1", PendingWriteKind.UPDATE, "edit"))
        val (create, edit) = queue.pending()

        queue.recordFailure(create)
        queue.recordFailure(edit)
        queue.recordFailure(edit)
        queue.resetAttempts(edit)

        assertEquals(listOf(1, 0), queue.pending().map { it.attempts })
    }

    @Test
    fun shouldTreatAWriteWithNoKeyAsNamingTheRow() = runTest {
        val queue = newQueue()
        queue.enqueue(write("1", PendingWriteKind.UPDATE))

        queue.remove(write("1", PendingWriteKind.UPDATE))

        assertEquals(emptyList(), queue.pending())
    }
}
