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
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import dev.daymor.ultimanexus.kmp.store.PendingWrite
import dev.daymor.ultimanexus.kmp.store.PendingWriteKind
import dev.daymor.ultimanexus.kmp.store.SyncEngine
import dev.daymor.ultimanexus.kmp.store.SyncState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable

/**
 * Behaviour of the SQLDelight-backed store and queue against a real SQLite database.
 *
 * Runs on the JVM because that is the only target this repository can link a SQLite driver for: the native driver links
 * the platform's own libsqlite3, which needs a development package a stock Linux machine does not ship, and Apple's is
 * only reachable from macOS. The concurrency assertion below is what matters most here — the JDBC driver holds ONE
 * connection, so it is the strictest case for the store's write serialisation, not the most forgiving.
 */
class SqlDelightStoreBehaviourTest {

    @Serializable private data class Row(val id: String, val name: String)

    private val entity = "Row"

    private suspend fun testStoreDatabase(): StoreHandle =
        openStoreDatabase(JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY))

    private fun store(database: StoreHandle) = SqlDelightEntityStore(database, entity, Row.serializer()) { it.id }

    @Test
    fun shouldReplaceTheRowWhenPuttingTheSameIdentityTwice() = runTest {
        val store = store(testStoreDatabase())

        store.put(Row("1", "first"))
        store.put(Row("1", "second"))

        assertEquals(listOf(Row("1", "second")), store.findAll())
    }

    @Test
    fun shouldKeepInsertionOrderWhenReplacingAnExistingRow() = runTest {
        val store = store(testStoreDatabase())
        store.putAll(listOf(Row("1", "a"), Row("2", "b"), Row("3", "c")))

        store.put(Row("1", "changed"))

        assertEquals(
            listOf("1", "2", "3"),
            store.findAll().map { it.id },
            "a screen must not reshuffle because an unrelated row changed",
        )
    }

    @Test
    fun shouldHoldExactlyTheGivenRowsWhenReplacing() = runTest {
        val store = store(testStoreDatabase())
        store.putAll(listOf(Row("1", "a"), Row("2", "b")))

        store.replaceAll(listOf(Row("2", "b"), Row("3", "c")))

        assertEquals(listOf(Row("2", "b"), Row("3", "c")), store.findAll())
    }

    @Test
    fun shouldKeepOnlyTheNamedRowsOfThisEntityWhenRemovingAllExcept() = runTest {
        val database = testStoreDatabase()
        val store = store(database)
        val other = SqlDelightEntityStore(database, "Other", Row.serializer()) { it.id }
        store.putAll(listOf(Row("1", "a"), Row("2", "b"), Row("3", "c")))
        other.putAll(listOf(Row("9", "z")))

        store.removeAllExcept(setOf("3", "1", "unknown"))

        assertEquals(listOf(Row("1", "a"), Row("3", "c")), store.findAll())
        assertEquals(listOf(Row("9", "z")), other.findAll(), "another entity's rows must not be pruned")
    }

    @Test
    fun shouldObserveTheRowsAsTheyStand() = runTest {
        val store = store(testStoreDatabase())
        store.put(Row("1", "a"))

        assertEquals(listOf(Row("1", "a")), store.observeAll().first())
    }

    @Test
    fun shouldObserveNullWhenTheRowIsAbsent() = runTest {
        assertNull(store(testStoreDatabase()).observeById("missing").first())
    }

    @Test
    fun shouldRemoveOnlyTheNamedRow() = runTest {
        val store = store(testStoreDatabase())
        store.putAll(listOf(Row("1", "a"), Row("2", "b")))

        store.removeById("1")

        assertEquals(listOf(Row("2", "b")), store.findAll())
    }

    @Test
    fun shouldKeepEveryRowWhenManyWritersPutAtOnce() = runTest {
        val store = store(testStoreDatabase())
        val writers = 8
        val rowsPerWriter = 16

        withContext(Dispatchers.Default) {
            (0 until writers)
                .map { writer ->
                    async { store.putAll((0 until rowsPerWriter).map { row -> Row("$writer-$row", "value") }) }
                }
                .awaitAll()
        }

        assertEquals(
            writers * rowsPerWriter,
            store.findAll().size,
            "concurrent writers resolving the same sequence must not corrupt the batch",
        )
    }

    @Test
    fun shouldKeepTheOrderChangesWereMadeIn() = runTest {
        val queue = SqlDelightPendingWriteQueue(testStoreDatabase(), entity)

        queue.enqueue(PendingWrite(entity, "1", PendingWriteKind.SAVE))
        queue.enqueue(PendingWrite(entity, "2", PendingWriteKind.SAVE))
        queue.enqueue(PendingWrite(entity, "3", PendingWriteKind.SAVE))

        assertEquals(listOf("1", "2", "3"), queue.pending().map { it.id })
    }

    @Test
    fun shouldKeepAReEditedChangeInItsOriginalPlace() = runTest {
        val queue = SqlDelightPendingWriteQueue(testStoreDatabase(), entity)
        queue.enqueue(PendingWrite(entity, "1", PendingWriteKind.SAVE, body = "first"))
        queue.enqueue(PendingWrite(entity, "2", PendingWriteKind.SAVE))

        queue.enqueue(PendingWrite(entity, "1", PendingWriteKind.SAVE, body = "second"))

        assertEquals(
            listOf("1", "2"),
            queue.pending().map { it.id },
            "re-editing a row must not push it behind changes made after it",
        )
    }

    @Test
    fun shouldKeepOnlyTheLatestChangeForOneRow() = runTest {
        val queue = SqlDelightPendingWriteQueue(testStoreDatabase(), entity)
        queue.enqueue(PendingWrite(entity, "1", PendingWriteKind.UPDATE, body = "edited"))

        queue.enqueue(PendingWrite(entity, "1", PendingWriteKind.DELETE))

        assertEquals(
            listOf(PendingWriteKind.DELETE),
            queue.pending().map { it.kind },
            "the server only ever needs a row's latest intent",
        )
    }

    @Test
    fun shouldStoreTheKeyOfEveryWriteAndRestoreItAfterAReopen() = runTest {
        val database = testStoreDatabase()
        val queue = SqlDelightPendingWriteQueue(database, entity)
        queue.enqueue(PendingWrite(entity, "1", PendingWriteKind.SAVE, body = "a"))
        queue.enqueue(PendingWrite(entity, "2", PendingWriteKind.UPDATE, body = "b"))
        queue.recordFailure(PendingWrite(entity, "1", PendingWriteKind.SAVE))
        val keys = queue.pending().map { it.idempotencyKey }

        val reopened = SqlDelightPendingWriteQueue(database, entity).pending()

        assertEquals(
            keys,
            reopened.map { it.idempotencyKey },
            "a retry after a restart carries the first attempt's key",
        )
        assertEquals(2, keys.filterNotNull().toSet().size, "and no two writes share one")
        assertEquals(1, reopened.first().attempts)
    }

    @Test
    fun shouldKeepTheKeyWhenTheSameRequestIsQueuedAgainAndRenewItWhenTheBodyChanges() = runTest {
        val queue = SqlDelightPendingWriteQueue(testStoreDatabase(), entity)
        queue.enqueue(PendingWrite(entity, "1", PendingWriteKind.UPDATE, body = "a"))
        val first = queue.pending().single().idempotencyKey

        queue.enqueue(PendingWrite(entity, "1", PendingWriteKind.UPDATE, body = "a"))
        assertEquals(first, queue.pending().single().idempotencyKey)

        queue.enqueue(PendingWrite(entity, "1", PendingWriteKind.UPDATE, body = "b"))
        assertNotEquals(first, queue.pending().single().idempotencyKey)
        assertNotNull(queue.pending().single().idempotencyKey)
    }

    @Test
    fun shouldMoveAQueueFromBeforeKeysExistedIntoTheCurrentOneGivingEachWriteAKey() = runTest {
        val database = testStoreDatabase()
        database.queries.upsertPending(entity, "1", "UPDATE", "b", 1L, 1L)
        database.queries.upsertPending(entity, "2", "SAVE", "c", 0L, 2L)
        database.queries.upsertPendingVersion(entity, "1", "v3")

        database.moveLegacyPendingWrites()
        database.moveLegacyPendingWrites()

        val moved = SqlDelightPendingWriteQueue(database, entity).pending()
        assertEquals(listOf("1", "2"), moved.map { it.id }, "the order survives")
        assertEquals(listOf("v3", null), moved.map { it.baseVersion })
        assertEquals(1, moved.first().attempts)
        assertEquals(2, moved.mapNotNull { it.idempotencyKey }.toSet().size, "each write got a key of its own")
        assertEquals(emptyList(), database.queries.selectLegacyPending { _, id, _, _, _, _, _ -> id }.awaitAsList())
    }

    @Test
    fun shouldLeaveNoQueuedChangeBehindWhenItIsRemovedOrTheQueueCleared() = runTest {
        val queue = SqlDelightPendingWriteQueue(testStoreDatabase(), entity)
        queue.enqueue(PendingWrite(entity, "1", PendingWriteKind.SAVE, body = "a"))
        queue.remove(queue.pending().single())
        assertEquals(emptyList(), queue.pending())

        queue.enqueue(PendingWrite(entity, "2", PendingWriteKind.SAVE, body = "a"))
        queue.clear()
        assertEquals(emptyList(), queue.pending())
    }

    @Test
    fun shouldNotMergeAnEditIntoACreateThatWasAlreadySent() = runTest {
        val queue = SqlDelightPendingWriteQueue(testStoreDatabase(), entity)
        queue.enqueue(PendingWrite(entity, "1", PendingWriteKind.SAVE, body = "first"))
        val create = queue.pending().single()
        queue.markDispatched(create)

        queue.enqueue(PendingWrite(entity, "1", PendingWriteKind.UPDATE, body = "edited"))

        val held = queue.pending()
        assertEquals(listOf(PendingWriteKind.SAVE, PendingWriteKind.UPDATE), held.map { it.kind })
        assertEquals(listOf("first", "edited"), held.map { it.body })
        assertEquals(
            create.idempotencyKey,
            held.first().idempotencyKey,
            "the create that may have landed keeps its key",
        )
        assertNotEquals(held.first().idempotencyKey, held.last().idempotencyKey)
        assertEquals(true, held.first().dispatched)
    }

    @Test
    fun shouldKeepTheSentCreateAndQueueTheDeleteBehindItInsteadOfCancellingBoth() = runTest {
        val queue = SqlDelightPendingWriteQueue(testStoreDatabase(), entity)
        queue.enqueue(PendingWrite(entity, "1", PendingWriteKind.SAVE, body = "first"))
        queue.markDispatched(queue.pending().single())

        queue.enqueue(PendingWrite(entity, "1", PendingWriteKind.DELETE))

        assertEquals(listOf(PendingWriteKind.SAVE, PendingWriteKind.DELETE), queue.pending().map { it.kind })
    }

    @Test
    fun shouldMergeAnEditIntoTheChangeBehindASentCreateAndKeepOtherRowsInPlace() = runTest {
        val queue = SqlDelightPendingWriteQueue(testStoreDatabase(), entity)
        queue.enqueue(PendingWrite(entity, "1", PendingWriteKind.SAVE, body = "first"))
        queue.markDispatched(queue.pending().single())
        queue.enqueue(PendingWrite(entity, "2", PendingWriteKind.SAVE, body = "other"))
        queue.enqueue(PendingWrite(entity, "1", PendingWriteKind.UPDATE, body = "edit-1"))

        queue.enqueue(PendingWrite(entity, "1", PendingWriteKind.UPDATE, body = "edit-2"))

        assertEquals(listOf("first", "other", "edit-2"), queue.pending().map { it.body })
    }

    @Test
    fun shouldRememberThatAChangeWasSentAcrossAReopen() = runTest {
        val database = testStoreDatabase()
        val queue = SqlDelightPendingWriteQueue(database, entity)
        queue.enqueue(PendingWrite(entity, "1", PendingWriteKind.SAVE, body = "first"))
        queue.markDispatched(queue.pending().single())

        assertEquals(true, SqlDelightPendingWriteQueue(database, entity).pending().single().dispatched)
    }

    @Test
    fun shouldKeepAChangeEditedWhileItWasBeingSentWhenTheSendCompletes() = runTest {
        val queue = SqlDelightPendingWriteQueue(testStoreDatabase(), entity)
        queue.enqueue(PendingWrite(entity, "1", PendingWriteKind.UPDATE, body = "sent"))
        val inFlight = queue.pending().single()
        queue.markDispatched(inFlight)
        queue.enqueue(PendingWrite(entity, "1", PendingWriteKind.UPDATE, body = "edited meanwhile"))

        queue.remove(inFlight)

        assertEquals(listOf("edited meanwhile"), queue.pending().map { it.body }, "the edit must not be lost")
    }

    @Test
    fun shouldResetOnlyTheAttemptsOfTheNamedChange() = runTest {
        val queue = SqlDelightPendingWriteQueue(testStoreDatabase(), entity)
        queue.enqueue(PendingWrite(entity, "1", PendingWriteKind.SAVE, body = "first"))
        queue.markDispatched(queue.pending().single())
        queue.enqueue(PendingWrite(entity, "1", PendingWriteKind.UPDATE, body = "edit"))
        val (create, edit) = queue.pending()
        queue.recordFailure(create)
        queue.recordFailure(edit)

        queue.resetAttempts(create)

        assertEquals(listOf(0, 1), queue.pending().map { it.attempts })
    }

    @Test
    fun shouldSkipARowWhoseKindOnlyANewerBuildKnows() = runTest {
        val database = testStoreDatabase()
        val queue = SqlDelightPendingWriteQueue(database, entity)
        queue.enqueue(PendingWrite(entity, "1", PendingWriteKind.SAVE))
        database.queries.upsertEntry(entity, "key-2", "2", "MERGE", null, 0L, null, 0L, 2L)

        assertEquals(
            listOf("1"),
            queue.pending().map { it.id },
            "one unreadable row in a durable queue must not fail every future sync",
        )
    }

    @Test
    fun shouldRaiseOnlyTheFailedChangesAttemptCount() = runTest {
        val queue = SqlDelightPendingWriteQueue(testStoreDatabase(), entity)
        queue.enqueue(PendingWrite(entity, "1", PendingWriteKind.SAVE))
        queue.enqueue(PendingWrite(entity, "2", PendingWriteKind.SAVE))

        queue.recordFailure(PendingWrite(entity, "1", PendingWriteKind.SAVE))

        assertEquals(mapOf("1" to 1, "2" to 0), queue.pending().associate { it.id to it.attempts })
    }

    @Test
    fun shouldCountWhatIsWaiting() = runTest {
        val queue = SqlDelightPendingWriteQueue(testStoreDatabase(), entity)

        queue.enqueue(PendingWrite(entity, "1", PendingWriteKind.SAVE))

        assertEquals(1, queue.observePendingCount().first())
    }

    @Test
    fun shouldSeparateOneEntitysRowsFromAnothers() = runTest {
        val database = testStoreDatabase()
        val rows = store(database)
        val others = SqlDelightEntityStore(database, "Other", Row.serializer()) { it.id }

        rows.put(Row("1", "mine"))
        others.put(Row("1", "theirs"))

        assertEquals(listOf(Row("1", "mine")), rows.findAll(), "one database has to serve many entities")
    }

    @Test
    fun shouldDriveTheSyncEngineExactlyAsTheInMemoryStoreDoes() = runTest {
        val database = testStoreDatabase()
        val queue = SqlDelightPendingWriteQueue(database, entity)
        queue.enqueue(PendingWrite(entity, "1", PendingWriteKind.SAVE))
        val pushed = mutableListOf<String>()

        val state =
            SyncEngine(
                    store = store(database),
                    queue = queue,
                    push = { pushed.add(it.id) },
                    pull = { listOf(Row("1", "from server")) },
                )
                .sync()

        assertEquals(listOf("1"), pushed)
        assertEquals(SyncState.Synced, state, "the engine must not care which store backs it")
        assertEquals(listOf(Row("1", "from server")), store(database).findAll())
    }
}
