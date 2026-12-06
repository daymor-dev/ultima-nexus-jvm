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

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import dev.daymor.ultimanexus.kmp.store.PendingWrite
import dev.daymor.ultimanexus.kmp.store.PendingWriteKind
import dev.daymor.ultimanexus.kmp.store.rewrite
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

/**
 * The durable halves of offline sync: the version a queued change was based on, the merge of two changes to one row,
 * and the identities a create received, each against a real SQLite database and across a simulated restart.
 */
class SqlDelightOfflineSyncTest {

    private suspend fun database(): StoreHandle = openStoreDatabase(JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY))

    private fun write(id: String, kind: PendingWriteKind, body: String? = null, baseVersion: String? = null) =
        PendingWrite("Playlist", id, kind, body, baseVersion = baseVersion)

    @Test
    fun shouldPersistTheVersionAChangeWasBasedOn() = runTest {
        val queue = SqlDelightPendingWriteQueue(database(), "Playlist")

        queue.enqueue(write("p1", PendingWriteKind.UPDATE, "{}", baseVersion = "4"))

        assertEquals("4", queue.pending().single().baseVersion)
    }

    @Test
    fun shouldReadARowQueuedBeforeVersionsExistAsHavingNoVersion() = runTest {
        val database = database()
        database.queries.upsertPending("Playlist", "old", "UPDATE", "{}", 0, 1)
        database.moveLegacyPendingWrites()
        val queue = SqlDelightPendingWriteQueue(database, "Playlist")

        val held = queue.pending().single()

        assertNull(held.baseVersion, "an older queue has no version, which means an unconditional write")
        assertEquals("old", held.id)
    }

    @Test
    fun shouldKeepACreateACreateWhenItIsEditedBeforeItWasSent() = runTest {
        val queue = SqlDelightPendingWriteQueue(database(), "Playlist")
        queue.enqueue(write("local", PendingWriteKind.SAVE, "first"))

        queue.enqueue(write("local", PendingWriteKind.UPDATE, "second"))

        val held = queue.pending().single()
        assertEquals(PendingWriteKind.SAVE, held.kind)
        assertEquals("second", held.body)
    }

    @Test
    fun shouldLeaveNothingQueuedForARowCreatedAndDeletedOffline() = runTest {
        val queue = SqlDelightPendingWriteQueue(database(), "Playlist")
        queue.enqueue(write("local", PendingWriteKind.SAVE, "first"))

        queue.enqueue(write("local", PendingWriteKind.DELETE))

        assertTrue(queue.pending().isEmpty())
    }

    @Test
    fun shouldKeepTheFirstEditsVersionAndPositionWhenTheRowIsEditedAgain() = runTest {
        val queue = SqlDelightPendingWriteQueue(database(), "Playlist")
        queue.enqueue(write("a", PendingWriteKind.UPDATE, "a1", baseVersion = "1"))
        queue.enqueue(write("b", PendingWriteKind.UPDATE, "b1", baseVersion = "7"))

        queue.enqueue(write("a", PendingWriteKind.UPDATE, "a2"))

        assertEquals(listOf("a", "b"), queue.pending().map { it.id })
        assertEquals("1", queue.pending().first().baseVersion)
        assertEquals("a2", queue.pending().first().body)
    }

    @Test
    fun shouldDropTheVersionWithTheChangeOnceItWasSent() = runTest {
        val database = database()
        val queue = SqlDelightPendingWriteQueue(database, "Playlist")
        val change = write("a", PendingWriteKind.UPDATE, "a1", baseVersion = "1")
        queue.enqueue(change)

        queue.remove(change)
        queue.enqueue(write("a", PendingWriteKind.UPDATE, "a2"))

        assertNull(queue.pending().single().baseVersion, "a stale version must not outlive the change it belonged to")
    }

    @Test
    fun shouldKeepTheQueueAndTheIdentitiesAcrossARestart() = runTest {
        val file = File.createTempFile("offline-sync", ".db")
        file.deleteOnExit()
        val url = "jdbc:sqlite:${file.absolutePath}"

        val before = openStoreDatabase(JdbcSqliteDriver(url))
        SqlDelightLocalIdMap(before).expect("local-1")
        SqlDelightLocalIdMap(before).resolve("local-1", "server-9")
        SqlDelightLocalIdMap(before).expect("local-2")
        SqlDelightPendingWriteQueue(before, "Entry")
            .enqueue(PendingWrite("Entry", "local-3", PendingWriteKind.SAVE, "{\"playlist\":{\"id\":\"local-1\"}}"))

        val after = openStoreDatabase(JdbcSqliteDriver(url))
        val ids = SqlDelightLocalIdMap(after)
        val queued = SqlDelightPendingWriteQueue(after, "Entry").pending().single()

        assertEquals(mapOf("local-1" to "server-9", "local-2" to null), ids.entries())
        assertEquals("{\"playlist\":{\"id\":\"server-9\"}}", ids.rewrite(queued.body.orEmpty()))
    }

    @Test
    fun shouldNotForgetAnAnswerWhenTheSameCreateIsExpectedAgain() = runTest {
        val ids = SqlDelightLocalIdMap(database())
        ids.expect("local-1")
        ids.resolve("local-1", "server-9")

        ids.expect("local-1")

        assertEquals("server-9", ids.entries()["local-1"])
        ids.clear()
        assertTrue(ids.entries().isEmpty())
    }
}
