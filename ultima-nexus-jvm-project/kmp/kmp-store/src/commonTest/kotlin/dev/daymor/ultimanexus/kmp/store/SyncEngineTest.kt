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
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest

/** Behaviour of the push-then-pull cycle, including what it does when the server cannot be reached. */
class SyncEngineTest {

    private data class Row(val id: String, val name: String)

    private fun write(id: String, kind: PendingWriteKind = PendingWriteKind.SAVE) =
        PendingWrite(entity = "Row", id = id, kind = kind, body = null)

    private fun engine(
        store: EntityStore<Row> = InMemoryEntityStore { it.id },
        queue: PendingWriteQueue = InMemoryPendingWriteQueue(),
        push: suspend (PendingWrite) -> Unit = {},
        pull: suspend () -> List<Row> = { emptyList() },
        maxAttempts: Int = 3,
        progressive: ProgressivePull<Row>? = null,
    ) = SyncEngine(store, queue, push, pull, maxAttempts, progressive)

    private fun pages(vararg pages: List<Row>, failAfter: Int? = null, onPage: suspend (Int) -> Unit = {}) =
        ProgressivePull<Row>(identity = { it.id }) { emit ->
            pages.forEachIndexed { index, page ->
                if (failAfter == index) {
                    throw KmpClientException("page ${index + 1} failed")
                }
                onPage(index)
                emit(page)
            }
            if (failAfter == pages.size) {
                throw KmpClientException("trailing page failed")
            }
        }

    private fun rows(from: Int, to: Int) = (from..to).map { Row("r$it", "row $it") }

    @Test
    fun shouldPushOneChangeOnlyOnceWhenTwoCyclesOverlap() = runTest {
        val pushed = mutableListOf<String>()
        val queue = InMemoryPendingWriteQueue()
        queue.enqueue(write("1"))
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val engine =
            engine(
                queue = queue,
                push = { change ->
                    pushed.add(change.id)
                    started.complete(Unit)
                    release.await()
                },
            )

        val first = launch { engine.sync() }
        started.await()
        val second = launch { engine.sync() }
        release.complete(Unit)
        first.join()
        second.join()

        assertEquals(listOf("1"), pushed, "an overlapping cycle re-sent the same change")
    }

    @Test
    fun shouldReportSyncedWhenNothingWasQueuedAndThePullSucceeded() = runTest {
        assertEquals(SyncState.Synced, engine().sync())
    }

    @Test
    fun shouldPushEveryQueuedChangeBeforePullingSoAPullCannotUndoIt() = runTest {
        val order = mutableListOf<String>()
        val queue = InMemoryPendingWriteQueue()
        queue.enqueue(write("1"))

        engine(
                queue = queue,
                push = { order.add("push-${it.id}") },
                pull = {
                    order.add("pull")
                    emptyList()
                },
            )
            .sync()

        assertEquals(listOf("push-1", "pull"), order)
    }

    @Test
    fun shouldDrainTheQueueWhenEveryPushSucceeded() = runTest {
        val queue = InMemoryPendingWriteQueue()
        queue.enqueue(write("1"))
        queue.enqueue(write("2"))

        val state = engine(queue = queue).sync()

        assertEquals(emptyList(), queue.pending())
        assertEquals(SyncState.Synced, state)
    }

    @Test
    fun shouldPushInTheOrderTheRowsWereChanged() = runTest {
        val pushed = mutableListOf<String>()
        val queue = InMemoryPendingWriteQueue()
        queue.enqueue(write("1", PendingWriteKind.SAVE))
        queue.enqueue(write("2", PendingWriteKind.DELETE))

        engine(queue = queue, push = { pushed.add(it.id) }).sync()

        assertEquals(listOf("1", "2"), pushed, "what happened first must reach the server first")
    }

    @Test
    fun shouldPushOnlyTheLatestChangeWhenOneRowWasChangedTwice() = runTest {
        val pushed = mutableListOf<String>()
        val queue = InMemoryPendingWriteQueue()
        queue.enqueue(write("1", PendingWriteKind.UPDATE))
        queue.enqueue(write("1", PendingWriteKind.DELETE))

        engine(queue = queue, push = { pushed.add(it.kind.name) }).sync()

        assertEquals(
            listOf("DELETE"),
            pushed,
            "the server only ever needs a row's latest intent, and a delete supersedes an edit",
        )
    }

    @Test
    fun shouldStoreWhatThePullReturnedSoTheScreenEndsOnServerTruth() = runTest {
        val store = InMemoryEntityStore<Row> { it.id }

        engine(store = store, pull = { listOf(Row("1", "from-server")) }).sync()

        assertEquals(listOf(Row("1", "from-server")), store.findAll())
    }

    @Test
    fun shouldDropARowThePullNoLongerReturnsSoARemoteDeleteReachesTheScreen() = runTest {
        val store = InMemoryEntityStore<Row> { it.id }
        store.putAll(listOf(Row("1", "a"), Row("2", "deleted-elsewhere")))

        engine(store = store, pull = { listOf(Row("1", "a")) }).sync()

        assertEquals(
            listOf(Row("1", "a")),
            store.findAll(),
            "merging would leave a row someone else deleted on screen forever",
        )
    }

    @Test
    fun shouldKeepTheChangeQueuedWhenItsPushFailed() = runTest {
        val queue = InMemoryPendingWriteQueue()
        queue.enqueue(write("1"))

        val state = engine(queue = queue, push = { throw SyncInterruption("offline") }).sync()

        assertEquals(1, queue.pending().size, "a change must never be lost to a bad connection")
        assertEquals(SyncState.Failed(KmpFailure(KmpFailureKind.UNKNOWN, "offline"), 1), state)
    }

    @Test
    fun shouldRaiseTheAttemptCountWhenAPushFailed() = runTest {
        val queue = InMemoryPendingWriteQueue()
        queue.enqueue(write("1"))
        val failing = engine(queue = queue, push = { throw SyncInterruption("offline") })

        failing.sync()
        failing.sync()

        assertEquals(2, queue.pending().single().attempts)
    }

    @Test
    fun shouldStopRetryingAChangeThatReachedTheAttemptCeiling() = runTest {
        var pushes = 0
        val queue = InMemoryPendingWriteQueue()
        queue.enqueue(write("1"))
        val failing =
            engine(
                queue = queue,
                push = {
                    pushes++
                    throw SyncInterruption("refused")
                },
                maxAttempts = 2,
            )

        repeat(4) { failing.sync() }

        assertEquals(2, pushes, "a change the server keeps refusing must not be retried forever")
    }

    private fun failing(kind: KmpFailureKind) = KmpClientException("failed", KmpFailure(kind, "failed"))

    @Test
    fun shouldNotConsumeAttemptsWhenTheDeviceCannotReachTheServer() = runTest {
        val queue = InMemoryPendingWriteQueue()
        queue.enqueue(write("1"))
        val offline = engine(queue = queue, push = { throw failing(KmpFailureKind.OFFLINE) }, maxAttempts = 3)

        repeat(10) { offline.sync() }

        assertEquals(0, queue.pending().single().attempts, "a tunnel must not abandon the queue")
        assertEquals(SyncState.Failed(KmpFailure(KmpFailureKind.OFFLINE, "failed"), 1, 0), offline.sync())
    }

    @Test
    fun shouldNotConsumeAttemptsOnTimeoutServerErrorOrThrottling() = runTest {
        for (kind in listOf(KmpFailureKind.TIMEOUT, KmpFailureKind.SERVER_ERROR, KmpFailureKind.THROTTLED)) {
            val queue = InMemoryPendingWriteQueue()
            queue.enqueue(write("1"))
            val engine = engine(queue = queue, push = { throw failing(kind) }, maxAttempts = 1)

            engine.sync()
            engine.sync()

            assertEquals(0, queue.pending().single().attempts, "$kind is transient, not a refusal")
        }
    }

    @Test
    fun shouldConsumeAttemptsWhenTheServerRefusedTheChange() = runTest {
        for (kind in listOf(KmpFailureKind.INVALID, KmpFailureKind.FORBIDDEN, KmpFailureKind.NOT_FOUND)) {
            val queue = InMemoryPendingWriteQueue()
            queue.enqueue(write("1"))
            val engine = engine(queue = queue, push = { throw failing(kind) }, maxAttempts = 2)

            repeat(3) { engine.sync() }

            assertEquals(2, queue.pending().single().attempts, "$kind is a refusal and counts")
        }
    }

    @Test
    fun shouldPushAChangeAgainOnceTheConnectionIsBackAfterManyOfflineCycles() = runTest {
        val queue = InMemoryPendingWriteQueue()
        queue.enqueue(write("1"))
        var online = false
        val pushed = mutableListOf<String>()
        val engine =
            engine(
                queue = queue,
                push = {
                    if (!online) throw failing(KmpFailureKind.OFFLINE)
                    pushed.add(it.id)
                },
            )

        repeat(6) { engine.sync() }
        online = true
        val state = engine.sync()

        assertEquals(listOf("1"), pushed)
        assertEquals(SyncState.Synced, state)
    }

    @Test
    fun shouldStillPushLaterChangesWhenAnEarlierOneIsStuck() = runTest {
        val pushed = mutableListOf<String>()
        val queue = InMemoryPendingWriteQueue()
        queue.enqueue(write("stuck").copy(attempts = 5))
        queue.enqueue(write("fresh"))

        engine(queue = queue, push = { pushed.add(it.id) }, maxAttempts = 2).sync()

        assertEquals(listOf("fresh"), pushed, "one permanently-refused change must not block every change behind it")
    }

    @Test
    fun shouldCountAStuckChangeAsAbandonedRatherThanAsPending() = runTest {
        val queue = InMemoryPendingWriteQueue()
        queue.enqueue(write("stuck").copy(attempts = 5))

        val state = engine(queue = queue, maxAttempts = 2).sync()

        assertTrue(
            state is SyncState.Pending && state.count == 0 && state.abandoned == 1,
            "a badge counting a change nothing will ever send reads as a bug; was $state",
        )
    }

    @Test
    fun shouldDropTheStuckChangesWhenAskedToDiscardThem() = runTest {
        val queue = InMemoryPendingWriteQueue()
        queue.enqueue(write("stuck").copy(attempts = 5))
        queue.enqueue(write("fresh"))
        val stuck = engine(queue = queue, maxAttempts = 2)

        stuck.discardStuck()

        assertEquals(listOf("fresh"), queue.pending().map { it.id })
    }

    @Test
    fun shouldPutAStuckChangeBackIntoRotationWhenAskedToRetryIt() = runTest {
        val pushed = mutableListOf<String>()
        val queue = InMemoryPendingWriteQueue()
        queue.enqueue(write("stuck").copy(attempts = 5))
        val stuck = engine(queue = queue, push = { pushed.add(it.id) }, maxAttempts = 2)

        stuck.retryStuck()
        stuck.sync()

        assertEquals(listOf("stuck"), pushed, "a refusal whose cause was fixed deserves another try")
    }

    @Test
    fun shouldReportAnUnexpectedPushFailureAsStateRatherThanCrash() = runTest {
        val queue = InMemoryPendingWriteQueue()
        queue.enqueue(write("1"))

        val state = engine(queue = queue, push = { throw IllegalStateException("malformed queued body") }).sync()

        assertTrue(
            state is SyncState.Failed,
            "on a device an exception escaping the state holder's scope is a crash; was $state",
        )
        assertEquals(1, queue.pending().single().attempts, "the change stays queued with its failure recorded")
    }

    @Test
    fun shouldReportAnUnexpectedPullFailureAsStateRatherThanCrash() = runTest {
        val state = engine(pull = { throw IllegalStateException("store rejected the rows") }).sync()

        assertEquals(SyncState.Failed(KmpFailure(KmpFailureKind.UNKNOWN, "store rejected the rows"), 0), state)
    }

    @Test
    fun shouldLetCancellationEscapeSoAClosedScreenStopsItsSync() = runTest {
        var completed = false
        val job = launch {
            engine(pull = { awaitCancellation() }).sync()
            completed = true
        }
        testScheduler.advanceUntilIdle()

        job.cancelAndJoin()

        assertFalse(
            completed,
            "swallowing cancellation would leave a cancelled sync running and updating a closed screen",
        )
    }

    @Test
    fun shouldReportFailedWhenThePullCouldNotReachTheServer() = runTest {
        val state = engine(pull = { throw SyncInterruption("unreachable") }).sync()

        assertEquals(SyncState.Failed(KmpFailure(KmpFailureKind.UNKNOWN, "unreachable"), 0), state)
    }

    @Test
    fun shouldKeepWhatWasStoredWhenThePullFailed() = runTest {
        val store = InMemoryEntityStore<Row> { it.id }
        store.put(Row("1", "local"))

        engine(store = store, pull = { throw SyncInterruption("unreachable") }).sync()

        assertEquals(
            listOf(Row("1", "local")),
            store.findAll(),
            "a failed pull must not empty a screen that was showing data",
        )
    }

    // The defect this pins: a generated repository wraps a transport failure to say which sync step
    // broke, and reading only the top of the chain threw the classification away — every offline
    // sync reported UNKNOWN, so a screen said "Something went wrong" where it should have said the
    // device is offline. Seen on a real Android build before it was seen in a test.
    @Test
    fun shouldKeepTheClassificationWhenTheFailureIsWrapped() = runTest {
        val queue = InMemoryPendingWriteQueue()
        queue.enqueue(write("1"))
        val offline = KmpClientException("unreachable", KmpFailure(KmpFailureKind.OFFLINE, "no route"))
        val engine = engine(queue = queue, push = { throw SyncInterruption("push failed", offline) })

        val state = engine.sync()

        assertTrue(state is SyncState.Failed)
        assertEquals(KmpFailureKind.OFFLINE, state.failure.kind)
    }

    @Test
    fun shouldKeepTheClassificationThroughSeveralWrappings() = runTest {
        val queue = InMemoryPendingWriteQueue()
        queue.enqueue(write("1"))
        val timeout = KmpClientException("slow", KmpFailure(KmpFailureKind.TIMEOUT, "timed out"))
        val engine =
            engine(queue = queue, push = { throw SyncInterruption("outer", SyncInterruption("inner", timeout)) })

        val state = engine.sync()

        assertTrue(state is SyncState.Failed)
        assertEquals(KmpFailureKind.TIMEOUT, state.failure.kind)
    }

    // Anything with no classified cause stays unspecified: a decode or store fault is not something
    // a person can act on, and reporting it as OFFLINE would be a lie.
    @Test
    fun shouldStayUnspecifiedWhenNothingInTheChainWasClassified() = runTest {
        val queue = InMemoryPendingWriteQueue()
        queue.enqueue(write("1"))
        val engine = engine(queue = queue, push = { throw SyncInterruption("body no longer decodes") })

        val state = engine.sync()

        assertTrue(state is SyncState.Failed)
        assertEquals(KmpFailureKind.UNKNOWN, state.failure.kind)
    }

    @Test
    fun shouldWriteEachPageBeforeTheNextOneIsRequested() = runTest {
        val store = InMemoryEntityStore<Row> { it.id }
        val seenWhenRequested = mutableListOf<Int>()
        val progressive =
            pages(rows(1, 2), rows(3, 4), rows(5, 5), onPage = { seenWhenRequested.add(store.findAll().size) })

        val state = engine(store = store, progressive = progressive).sync()

        assertEquals(SyncState.Synced, state)
        assertEquals(listOf(0, 2, 4), seenWhenRequested, "a page was held back until the whole pull finished")
        assertEquals(5, store.findAll().size)
    }

    @Test
    fun shouldNotCallTheAllAtOncePullWhenAProgressivePullIsGiven() = runTest {
        var pulled = false
        val engine =
            engine(
                pull = {
                    pulled = true
                    emptyList()
                },
                progressive = pages(rows(1, 1)),
            )

        engine.sync()

        assertFalse(pulled, "both pulls ran, so the server was read twice")
    }

    @Test
    fun shouldRemoveRowsTheServerNoLongerHasOnlyAfterTheLastPage() = runTest {
        val store = InMemoryEntityStore<Row> { it.id }
        store.putAll(listOf(Row("gone", "deleted on the server"), Row("r1", "stale")))
        val stillThereBeforeEnd = mutableListOf<Boolean>()
        val progressive =
            pages(rows(1, 2), rows(3, 3), onPage = { stillThereBeforeEnd.add(store.findById("gone") != null) })

        engine(store = store, progressive = progressive).sync()

        assertEquals(listOf(true, true), stillThereBeforeEnd, "a row was pruned before the pull was complete")
        assertEquals(listOf("r1", "r2", "r3"), store.findAll().map { it.id }.sorted())
        assertEquals("row 1", store.findById("r1")?.name, "a pulled row must replace its stale copy")
    }

    @Test
    fun shouldKeepEveryStoredAndEveryPulledRowWhenALaterPageFails() = runTest {
        val store = InMemoryEntityStore<Row> { it.id }
        store.putAll(listOf(Row("old", "kept"), Row("r1", "stale")))
        val progressive = pages(rows(1, 2), rows(3, 4), failAfter = 1)

        val state = engine(store = store, progressive = progressive).sync()

        assertTrue(state is SyncState.Failed, "a pull cut short must be reported; was $state")
        assertEquals(
            listOf("old", "r1", "r2"),
            store.findAll().map { it.id }.sorted(),
            "page one must stay and nothing the server may still have must be pruned",
        )
        assertEquals("row 1", store.findById("r1")?.name)
    }

    @Test
    fun shouldNotPruneWhenTheFailureComesAfterTheLastPageWasWritten() = runTest {
        val store = InMemoryEntityStore<Row> { it.id }
        store.put(Row("old", "kept"))

        val state = engine(store = store, progressive = pages(rows(1, 1), failAfter = 1)).sync()

        assertTrue(state is SyncState.Failed)
        assertEquals(listOf("old", "r1"), store.findAll().map { it.id }.sorted())
    }

    @Test
    fun shouldReportHowManyRowsArrivedWhileThePullRuns() = runTest {
        val engine = engine(progressive = pages(rows(1, 2), rows(3, 5), onPage = {}))
        val seen = mutableListOf<SyncProgress>()
        val watcher = launch(UnconfinedTestDispatcher(testScheduler)) { engine.progress.toList(seen) }

        engine.sync()
        watcher.cancelAndJoin()

        assertEquals(
            listOf(
                SyncProgress.Idle,
                SyncProgress(loaded = 0, running = true),
                SyncProgress(loaded = 2, running = true),
                SyncProgress(loaded = 5, running = true),
                SyncProgress(loaded = 5, running = false),
            ),
            seen,
        )
    }

    @Test
    fun shouldKeepTheLoadedCountAfterAFailureSoAScreenCanSayHowFarItGot() = runTest {
        val engine = engine(progressive = pages(rows(1, 3), rows(4, 5), failAfter = 1))

        engine.sync()

        assertEquals(SyncProgress(loaded = 3, running = false), engine.progress.value)
    }

    @Test
    fun shouldStayIdleWhenThePullIsNotProgressive() = runTest {
        val engine = engine(pull = { rows(1, 3) })

        engine.sync()

        assertEquals(SyncProgress.Idle, engine.progress.value)
    }

    @Test
    fun shouldCountARowOnlyOnceWhenTwoPagesRepeatIt() = runTest {
        val store = InMemoryEntityStore<Row> { it.id }
        val engine = engine(store = store, progressive = pages(rows(1, 2), rows(2, 3)))

        engine.sync()

        assertEquals(3, store.findAll().size)
        assertEquals(SyncProgress(loaded = 3, running = false), engine.progress.value)
    }
}
