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

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import dev.daymor.ultimanexus.kmp.store.PendingWrite
import dev.daymor.ultimanexus.kmp.store.PendingWriteKind
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.absolutePathString
import kotlin.io.path.deleteIfExists
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.Serializable

/**
 * Durability of the SQLDelight-backed store and queue: what was written survives the database being closed and reopened
 * — the property that justifies the backend existing at all.
 *
 * Only these two tests are JVM-specific, because reopening needs a file path. Every driver-independent behaviour lives
 * in the `commonTest` suite, which every declared target runs against its own driver.
 */
class SqlDelightStoreTest {

    @Serializable private data class Row(val id: String, val name: String)

    private val entity = "Row"

    private val temporaryFiles = mutableListOf<Path>()

    private suspend fun database(path: String): StoreHandle = openStoreDatabase(JdbcSqliteDriver("jdbc:sqlite:$path"))

    private fun store(database: StoreHandle) = SqlDelightEntityStore(database, entity, Row.serializer()) { it.id }

    private fun temporaryFile(): String {

        val path = Files.createTempFile("ultima-nexus-store", ".db").also(Files::delete)
        temporaryFiles.add(path)
        return path.absolutePathString()
    }

    @AfterTest
    fun deleteTemporaryFiles() {

        temporaryFiles.forEach(Path::deleteIfExists)
        temporaryFiles.clear()
    }

    @Test
    fun shouldStillHoldTheRowsAfterTheDatabaseWasClosedAndReopened() = runTest {
        val path = temporaryFile()
        store(database(path)).put(Row("1", "written before the restart"))

        val reopened = store(database(path))

        assertEquals(
            listOf(Row("1", "written before the restart")),
            reopened.findAll(),
            "an in-memory store loses this, which is the whole reason this backend exists",
        )
    }

    @Test
    fun shouldStillHoldTheQueuedChangesAfterTheDatabaseWasClosedAndReopened() = runTest {
        val path = temporaryFile()
        SqlDelightPendingWriteQueue(database(path), entity)
            .enqueue(PendingWrite(entity, "1", PendingWriteKind.SAVE, body = "{}"))

        val reopened = SqlDelightPendingWriteQueue(database(path), entity)

        assertEquals(
            1,
            reopened.pending().size,
            "an edit made offline must not vanish because the application was killed",
        )
    }

    @Test
    fun shouldObserveTheQueuedChangesAfterTheDatabaseWasReopened() = runTest {
        val path = temporaryFile()
        SqlDelightPendingWriteQueue(database(path), entity)
            .enqueue(PendingWrite(entity, "1", PendingWriteKind.SAVE, body = "{}"))

        val observed = SqlDelightPendingWriteQueue(database(path), entity).observePending().first()

        assertEquals(listOf("1"), observed.map { it.id }, "an optimistic row must survive a restart with its queue")
    }

    @Test
    fun shouldStillHoldTheLinksAfterTheDatabaseWasClosedAndReopened() = runTest {
        val path = temporaryFile()
        SqlDelightLinkStore(database(path), entity).replaceAll("tags", mapOf("1" to setOf("a", "b")))

        val reopened = SqlDelightLinkStore(database(path), entity)

        assertEquals(
            mapOf("1" to setOf("a", "b")),
            reopened.all("tags"),
            "tag chips and filters must read after a restart with no network",
        )
        assertEquals(mapOf("1" to setOf("a", "b")), reopened.observeAll("tags").first())
    }

    @Test
    fun shouldReplaceAndRemoveLinksDurably() = runTest {
        val path = temporaryFile()
        val links = SqlDelightLinkStore(database(path), entity)
        links.replaceAll("tags", mapOf("1" to setOf("a", "b")))
        links.remove("tags", "1", "a")
        links.add("tags", "2", "c")

        assertEquals(
            mapOf("1" to setOf("b"), "2" to setOf("c")),
            SqlDelightLinkStore(database(path), entity).all("tags"),
        )
    }
}
