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

import dev.daymor.ultimanexus.kmp.client.KmpClientException
import dev.daymor.ultimanexus.kmp.client.KmpFailure
import dev.daymor.ultimanexus.kmp.client.KmpFailureKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

/**
 * What the engine does when the server refuses a queued change because the row changed underneath it.
 *
 * The rule under test is: the server's version wins, and the device is told. A refused update or delete leaves the
 * queue, the server's row stays in the store, and the loss is reported with what the user wrote so it can be offered
 * again.
 */
class SyncConflictTest {

    private data class Row(val id: String, val name: String, val version: String)

    private val staleVersion =
        KmpClientException("precondition failed", KmpFailure(KmpFailureKind.CONFLICT), status = 412)

    private fun update(id: String, body: String = "{\"name\":\"mine\"}", baseVersion: String? = "1") =
        PendingWrite(entity = "Row", id = id, kind = PendingWriteKind.UPDATE, body = body, baseVersion = baseVersion)

    private fun engine(
        queue: PendingWriteQueue,
        store: EntityStore<Row> = InMemoryEntityStore { it.id },
        push: suspend (PendingWrite) -> Unit,
        serverRows: () -> List<Row> = { listOf(Row("1", "theirs", "2")) },
    ) = SyncEngine(store, queue, push, { serverRows() }, versionOf = { it.version })

    @Test
    fun shouldDropARefusedUpdateAndReportItAsAConflictWithWhatTheUserWrote() = runTest {
        val queue = InMemoryPendingWriteQueue()
        queue.enqueue(update("1"))
        val engine = engine(queue, push = { throw staleVersion })

        val state = engine.sync()

        assertIs<SyncState.Conflicted>(state)
        val conflict = state.conflicts.single()
        assertEquals("1", conflict.id)
        assertEquals(PendingWriteKind.UPDATE, conflict.kind)
        assertEquals("{\"name\":\"mine\"}", conflict.rejectedBody, "the user's words must survive the refusal")
        assertEquals(Row("1", "theirs", "2"), conflict.serverRow, "the server's row is what the store now holds")
        assertTrue(queue.pending().isEmpty(), "retrying the same stale version would be refused forever")
    }

    @Test
    fun shouldKeepTheServerRowInTheStoreWhenTheEditLost() = runTest {
        val store = InMemoryEntityStore<Row> { it.id }
        val queue = InMemoryPendingWriteQueue()
        queue.enqueue(update("1"))

        engine(queue, store, push = { throw staleVersion }).sync()

        assertEquals(Row("1", "theirs", "2"), store.findById("1"))
    }

    @Test
    fun shouldNotLetTheNextPullHideTheConflict() = runTest {
        val queue = InMemoryPendingWriteQueue()
        queue.enqueue(update("1"))
        val engine = engine(queue, push = { throw staleVersion })
        engine.sync()

        val again = engine.sync()

        assertIs<SyncState.Conflicted>(again, "an unresolved conflict stays reported on every cycle")
        assertEquals(1, engine.conflicts.value.size)
    }

    @Test
    fun shouldTreatARefusedDeleteAsAConflictToo() = runTest {
        val queue = InMemoryPendingWriteQueue()
        queue.enqueue(PendingWrite("Row", "1", PendingWriteKind.DELETE, baseVersion = "1"))
        val engine = engine(queue, push = { throw staleVersion })

        engine.sync()

        val conflict = engine.conflicts.value.single()
        assertEquals(PendingWriteKind.DELETE, conflict.kind)
        assertNull(conflict.rejectedBody)
    }

    @Test
    fun shouldStillCountARefusedCreateAsAnOrdinaryFailure() = runTest {
        val queue = InMemoryPendingWriteQueue()
        queue.enqueue(PendingWrite("Row", "local-1", PendingWriteKind.SAVE, body = "{}"))
        val engine = engine(queue, push = { throw staleVersion })

        val state = engine.sync()

        assertIs<SyncState.Failed>(state, "a refused create is not a version conflict; the work stays queued")
        assertEquals(1, queue.pending().single().attempts)
        assertTrue(engine.conflicts.value.isEmpty())
    }

    @Test
    fun shouldQueueTheRejectedBodyAgainOnTheServersVersionWhenTheUserKeepsTheirEdit() = runTest {
        val queue = InMemoryPendingWriteQueue()
        queue.enqueue(update("1"))
        val pushed = mutableListOf<PendingWrite>()
        var refuse = true
        val engine =
            engine(
                queue,
                push = {
                    if (refuse) throw staleVersion
                    pushed.add(it)
                },
            )
        engine.sync()
        refuse = false

        engine.reapply(engine.conflicts.value.single())
        val state = engine.sync()

        assertEquals("{\"name\":\"mine\"}", pushed.single().body)
        assertEquals("2", pushed.single().baseVersion, "re-applied over the version the server holds now")
        assertEquals(SyncState.Synced, state)
        assertTrue(engine.conflicts.value.isEmpty())
    }

    @Test
    fun shouldForgetTheRefusedChangeWhenTheUserKeepsTheServersVersion() = runTest {
        val queue = InMemoryPendingWriteQueue()
        queue.enqueue(update("1"))
        val engine = engine(queue, push = { throw staleVersion })
        engine.sync()

        engine.dismissConflict(engine.conflicts.value.single())
        val state = engine.sync()

        assertEquals(SyncState.Synced, state)
        assertTrue(queue.pending().isEmpty())
    }

    @Test
    fun shouldDeleteTheRowAgainLocallyWhenARefusedDeleteIsReapplied() = runTest {
        val store = InMemoryEntityStore<Row> { it.id }
        val queue = InMemoryPendingWriteQueue()
        queue.enqueue(PendingWrite("Row", "1", PendingWriteKind.DELETE, baseVersion = "1"))
        val engine = engine(queue, store, push = { throw staleVersion })
        engine.sync()

        engine.reapply(engine.conflicts.value.single())

        assertNull(store.findById("1"))
        assertEquals("2", queue.pending().single().baseVersion)
    }

    @Test
    fun shouldPostponeAWriteThatIsNotReadyWithoutCountingAnAttempt() = runTest {
        val queue = InMemoryPendingWriteQueue()
        queue.enqueue(update("1"))
        val engine = engine(queue, push = { throw SyncDeferred("waiting for a create") })

        val state = engine.sync()

        assertEquals(SyncState.Pending(1, 0), state, "waiting is not failing")
        assertEquals(0, queue.pending().single().attempts)
    }
}
