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

@file:OptIn(ExperimentalWasmJsInterop::class)

package dev.daymor.ultimanexus.kmp.store

import kotlin.js.ExperimentalWasmJsInterop
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource
import kotlinx.coroutines.await
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest

/**
 * What only a real browser can prove: that a call returns after the IndexedDB transaction committed, that data outlives
 * a browsing context, that several contexts never lose one another's work, and how storage failures are reported.
 */
class IndexedDbDurabilityTest {

    private fun name(prefix: String) = "$prefix-${uniqueSuffix()}"

    private fun write(id: String) = PendingWrite("Row", id, PendingWriteKind.UPDATE, "b-$id")

    @Test
    fun shouldWaitForTheTransactionToCommitBeforeReturning() =
        runTest(timeout = 30.seconds) {
            val database = name("un-wait")
            val store = IndexedDbSnapshotStore(database)
            store.write("seed", "1")
            holdTransaction(database, HOLD_MILLISECONDS).await()

            val started = TimeSource.Monotonic.markNow()
            store.write("k", "v")
            val waited = started.elapsedNow().inWholeMilliseconds

            assertTrue(
                waited >= HOLD_MILLISECONDS / 2,
                "the write queued behind a busy transaction, so a call that returned early would be back in $waited ms",
            )
            assertEquals("v", IndexedDbSnapshotStore(database).read("k"))
        }

    @Test
    fun shouldFailAWriteWhoseTransactionAbortsAfterItsRequestSucceeded() =
        runTest(timeout = 30.seconds) {
            // The negative proof for the await: a store that settled on the request's success would report this write
            // as
            // done while the browser rolls it back.
            val database = name("un-abort")
            val aborting = IndexedDbSnapshotStore(database, abortingFactory("AbortError"))

            val failure = assertFailsWith<DurableStorageException> { aborting.write("k", "lost") }

            assertEquals(DurableStorageFailure.ABORTED, failure.failure)
            assertNull(IndexedDbSnapshotStore(database).read("k"), "nothing was committed")
            assertFailsWith<DurableStorageException> { aborting.update("k") { "lost" } }
            assertNull(IndexedDbSnapshotStore(database).read("k"), "nothing was committed by the update either")
        }

    @Test
    fun shouldReportAFullStorageAsQuotaExceededWithNothingHalfWritten() =
        runTest(timeout = 30.seconds) {
            val database = name("un-quota")
            val real = IndexedDbSnapshotStore(database)
            val queue = DurablePendingWriteQueue(real, "Row")
            queue.enqueue(write("1"))
            val full =
                DurablePendingWriteQueue(IndexedDbSnapshotStore(database, abortingFactory("QuotaExceededError")), "Row")

            val failure = assertFailsWith<DurableStorageException> { full.enqueue(write("2")) }

            assertEquals(DurableStorageFailure.QUOTA_EXCEEDED, failure.failure)
            assertEquals(listOf("1"), full.pending().map { it.id }, "the screen keeps showing what is stored")
            assertEquals(
                listOf("1"),
                DurablePendingWriteQueue(IndexedDbSnapshotStore(database), "Row").pending().map { it.id },
            )
        }

    @Test
    fun shouldReportUnavailableStorageAsATypedFailureOnEveryCall() =
        runTest(timeout = 30.seconds) {
            val blocked = IndexedDbSnapshotStore(name("un-blocked"), unavailableFactory("SecurityError"))
            val privateMode = IndexedDbSnapshotStore(name("un-private"), unavailableFactory("InvalidStateError"))

            for (store in listOf(blocked, privateMode)) {
                assertEquals(
                    DurableStorageFailure.UNAVAILABLE,
                    assertFailsWith<DurableStorageException> { store.read("k") }.failure,
                )
                assertEquals(
                    DurableStorageFailure.UNAVAILABLE,
                    assertFailsWith<DurableStorageException> { store.write("k", "v") }.failure,
                )
                assertEquals(
                    DurableStorageFailure.UNAVAILABLE,
                    assertFailsWith<DurableStorageException> {
                            DurablePendingWriteQueue(store, "Row").enqueue(write("1"))
                        }
                        .failure,
                )
            }
        }

    @Test
    fun shouldSurviveTheEndOfTheBrowsingContextThatWroteIt() =
        runTest(timeout = 30.seconds) {
            val database = name("un-context")
            val tab = openContext()
            val inTab = IndexedDbSnapshotStore(database, factoryOf(tab))
            val queue = DurablePendingWriteQueue(inTab, "Row")
            queue.enqueue(write("1"))
            queue.enqueue(PendingWrite("Row", "2", PendingWriteKind.SAVE, "created"))
            queue.recordFailure(write("1"))
            DurableLocalIdMap(inTab).expect("local-1")

            // The page is closed with the connection still open: nothing was closed politely.
            closeContext(tab)

            val reloaded = IndexedDbSnapshotStore(database)
            assertEquals(
                listOf(write("1").copy(attempts = 1), PendingWrite("Row", "2", PendingWriteKind.SAVE, "created")),
                DurablePendingWriteQueue(reloaded, "Row").pending().withoutKeys(),
            )
            assertEquals(mapOf("local-1" to null), DurableLocalIdMap(reloaded).entries())
        }

    @Test
    fun shouldKeepEveryChangeOfThreeContextsWritingTheSameEntityAtOnce() =
        runTest(timeout = 60.seconds) {
            val database = name("un-contexts")
            val frames = listOf(openContext(), openContext())
            val stores =
                frames.map { IndexedDbSnapshotStore(database, factoryOf(it)) } + IndexedDbSnapshotStore(database)
            val queues = stores.map { DurablePendingWriteQueue(it, "Row") }

            coroutineScope {
                queues.forEachIndexed { tab, queue ->
                    launch { repeat(CONTEXT_WRITES) { queue.enqueue(write("t$tab-$it")) } }
                }
            }

            frames.forEach(::closeContext)
            val pending = DurablePendingWriteQueue(IndexedDbSnapshotStore(database), "Row").pending().map { it.id }
            assertEquals(queues.size * CONTEXT_WRITES, pending.size, "no context replaced another's work")
            for (tab in queues.indices) {
                assertEquals(
                    (0 until CONTEXT_WRITES).map { "t$tab-$it" },
                    pending.filter { it.startsWith("t$tab-") },
                    "each context's changes stay in the order it made them",
                )
            }
        }

    @Test
    fun shouldReopenItsConnectionAfterItWasClosed() =
        runTest(timeout = 30.seconds) {
            val store = IndexedDbSnapshotStore(name("un-close"))
            store.write("k", "v")

            store.close()

            assertEquals("v", store.read("k"))
        }

    @Test
    fun shouldReportWhetherPersistentStorageWasGrantedAndHowMuchIsUsed() =
        runTest(timeout = 30.seconds) {
            val store = IndexedDbSnapshotStore(name("un-persist"))
            val restore = fakeStorageManager("yes", true, USAGE, QUOTA)
            try {
                assertTrue(store.requestPersistence())
                assertEquals(StorageStatus(true, USAGE.toLong(), QUOTA.toLong()), store.storageStatus())
            } finally {
                restoreStorageManager(restore)
            }
        }

    @Test
    fun shouldReportADeclinedMissingOrFailingPersistenceRequestAsNotPersistent() =
        runTest(timeout = 30.seconds) {
            val store = IndexedDbSnapshotStore(name("un-declined"))

            for (answer in listOf("no", "reject", "missing")) {
                val restore = fakeStorageManager(answer, false, USAGE, QUOTA)
                try {
                    assertEquals(false, store.requestPersistence(), "persist() answered $answer")
                    assertEquals(false, store.storageStatus().persistent)
                } finally {
                    restoreStorageManager(restore)
                }
            }
        }

    @Test
    fun shouldAnswerPersistenceAndStatusOnTheRealBrowser() =
        runTest(timeout = 30.seconds) {
            val store = IndexedDbSnapshotStore(name("un-real"))

            val granted = store.requestPersistence()
            val status = store.storageStatus()

            assertEquals(granted, status.persistent, "the status reports what the request produced")
            assertTrue((status.quotaBytes ?: 0L) > 0L, "the browser reports a quota")
        }

    private companion object {
        const val HOLD_MILLISECONDS = 400
        const val CONTEXT_WRITES = 10
        const val USAGE = 1234
        const val QUOTA = 99999
    }
}
