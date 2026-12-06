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
import kotlin.test.assertFails
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.Serializable

/**
 * The behaviour every durable store must have, whatever holds its snapshots.
 *
 * Run against an in-memory snapshot store on every target, and against IndexedDB in the browser, so the two can not
 * drift: the queue's ordering, coalescing and retry rules are the ones [InMemoryPendingWriteQueue] and the SQLDelight
 * queue already honour, and a "reload" here is a second store opened over the same snapshots.
 */
abstract class DurableStoresContract {

    /** A fresh, empty snapshot store; every call returns a distinct one. */
    protected abstract fun newSnapshots(): DurableSnapshotStore

    private fun write(id: String, kind: PendingWriteKind = PendingWriteKind.UPDATE, body: String? = "b-$id") =
        PendingWrite("Row", id, kind, body)

    // ---- the queue -------------------------------------------------------------------------------------------

    @Test
    fun shouldKeepTheOrderChangesWereMadeIn() = runTest {
        val queue = DurablePendingWriteQueue(newSnapshots(), "Row")

        queue.enqueue(write("1"))
        queue.enqueue(write("2"))
        queue.enqueue(write("3"))

        assertEquals(listOf("1", "2", "3"), queue.pending().map { it.id })
    }

    @Test
    fun shouldCountAndObserveWhatIsWaiting() = runTest {
        val queue = DurablePendingWriteQueue(newSnapshots(), "Row")
        queue.enqueue(write("1"))
        queue.enqueue(write("2"))

        assertEquals(2, queue.observePendingCount().first())
        assertEquals(listOf("1", "2"), queue.observePending().first().map { it.id })
    }

    @Test
    fun shouldSurviveAReloadWithOrderAttemptsAndVersion() = runTest {
        val snapshots = newSnapshots()
        val queue = DurablePendingWriteQueue(snapshots, "Row")
        queue.enqueue(PendingWrite("Row", "b", PendingWriteKind.UPDATE, "second", baseVersion = "v7"))
        queue.enqueue(write("a", PendingWriteKind.SAVE))
        queue.recordFailure(write("a"))
        queue.recordFailure(write("a"))

        val reloaded = DurablePendingWriteQueue(snapshots, "Row")

        assertEquals(
            listOf(
                PendingWrite("Row", "b", PendingWriteKind.UPDATE, "second", baseVersion = "v7"),
                PendingWrite("Row", "a", PendingWriteKind.SAVE, "b-a", attempts = 2),
            ),
            reloaded.pending().withoutKeys(),
        )
        assertEquals(2, reloaded.observePendingCount().first())
    }

    @Test
    fun shouldRestoreTheKeyOfEveryWriteAfterAReload() = runTest {
        val snapshots = newSnapshots()
        val queue = DurablePendingWriteQueue(snapshots, "Row")
        queue.enqueue(write("1"))
        queue.enqueue(write("2"))
        queue.recordFailure(write("1"))
        val keys = queue.pending().map { it.idempotencyKey }

        val reloaded = DurablePendingWriteQueue(snapshots, "Row").pending().map { it.idempotencyKey }

        assertEquals(keys, reloaded, "a retry after a restart must carry the key of the first attempt")
        assertEquals(2, reloaded.filterNotNull().toSet().size, "and no two writes share one")
    }

    @Test
    fun shouldReadAQueueStoredBeforeKeysExistedAndGiveItsWritesNoKeyYet() = runTest {
        val snapshots = newSnapshots()
        snapshots.write(
            DurablePendingWriteQueue.snapshotKey("Row"),
            """[{"entity":"Row","id":"1","kind":"UPDATE","body":"b","attempts":1}]""",
        )

        val queue = DurablePendingWriteQueue(snapshots, "Row")

        assertEquals(listOf(PendingWrite("Row", "1", PendingWriteKind.UPDATE, "b", attempts = 1)), queue.pending())
    }

    @Test
    fun shouldNotResurrectARemovedChangeAfterAReload() = runTest {
        val snapshots = newSnapshots()
        val queue = DurablePendingWriteQueue(snapshots, "Row")
        queue.enqueue(write("1"))
        queue.enqueue(write("2"))
        queue.recordFailure(write("1"))

        queue.remove(write("1"))

        assertEquals(listOf("2"), DurablePendingWriteQueue(snapshots, "Row").pending().map { it.id })
    }

    @Test
    fun shouldHoldNothingAfterClearEvenAfterAReload() = runTest {
        val snapshots = newSnapshots()
        val queue = DurablePendingWriteQueue(snapshots, "Row")
        queue.enqueue(write("1"))

        queue.clear()

        assertEquals(emptyList(), DurablePendingWriteQueue(snapshots, "Row").pending())
    }

    @Test
    fun shouldKeepOnlyTheLatestChangeForARowInItsOriginalPlace() = runTest {
        val queue = DurablePendingWriteQueue(newSnapshots(), "Row")
        queue.enqueue(write("1", body = "first"))
        queue.enqueue(write("2"))

        queue.enqueue(write("1", body = "second"))

        assertEquals(listOf("1" to "second", "2" to "b-2"), queue.pending().map { it.id to it.body })
    }

    @Test
    fun shouldKeepACreateACreateWhenItIsEditedBeforeItWasSent() = runTest {
        val queue = DurablePendingWriteQueue(newSnapshots(), "Row")
        queue.enqueue(write("1", PendingWriteKind.SAVE, "first"))

        queue.enqueue(write("1", PendingWriteKind.UPDATE, "edited"))

        assertEquals(listOf(PendingWrite("Row", "1", PendingWriteKind.SAVE, "edited")), queue.pending().withoutKeys())
    }

    @Test
    fun shouldQueueNothingWhenACreateIsDeletedBeforeItWasSent() = runTest {
        val snapshots = newSnapshots()
        val queue = DurablePendingWriteQueue(snapshots, "Row")
        queue.enqueue(write("1", PendingWriteKind.SAVE))

        queue.enqueue(write("1", PendingWriteKind.DELETE, null))

        assertEquals(emptyList(), DurablePendingWriteQueue(snapshots, "Row").pending())
    }

    @Test
    fun shouldKeepTheVersionTheFirstChangeWasBasedOn() = runTest {
        val queue = DurablePendingWriteQueue(newSnapshots(), "Row")
        queue.enqueue(PendingWrite("Row", "1", PendingWriteKind.UPDATE, "a", baseVersion = "v1"))

        queue.enqueue(PendingWrite("Row", "1", PendingWriteKind.DELETE))

        assertEquals("v1", queue.pending().single().baseVersion)
    }

    @Test
    fun shouldKeepEntitiesApart() = runTest {
        val snapshots = newSnapshots()
        DurablePendingWriteQueue(snapshots, "Row").enqueue(write("1"))
        DurablePendingWriteQueue(snapshots, "Other").enqueue(PendingWrite("Other", "9", PendingWriteKind.SAVE))

        assertEquals(listOf("1"), DurablePendingWriteQueue(snapshots, "Row").pending().map { it.id })
        assertEquals(listOf("9"), DurablePendingWriteQueue(snapshots, "Other").pending().map { it.id })
    }

    @Test
    fun shouldKeepAChangeOfAKindOnlyANewerBuildKnowsOutOfViewButNotLose() = runTest {
        val snapshots = newSnapshots()
        snapshots.write(
            DurablePendingWriteQueue.snapshotKey("Row"),
            """[{"entity":"Row","id":"x","kind":"FROM_THE_FUTURE","body":"z"},""" +
                """{"entity":"Row","id":"1","kind":"SAVE","body":"b"}]""",
        )
        val queue = DurablePendingWriteQueue(snapshots, "Row")

        assertEquals(listOf("1"), queue.pending().map { it.id }, "a sync must not choke on a kind it cannot push")
        queue.enqueue(write("2"))

        val raw = checkNotNull(snapshots.read(DurablePendingWriteQueue.snapshotKey("Row")))
        assertEquals(true, raw.contains("FROM_THE_FUTURE"), "downgrading must not destroy a newer build's change")
        assertEquals(listOf("1", "2"), queue.pending().map { it.id })
    }

    @Test
    fun shouldNotShowAChangeThatWasNotMadeDurable() = runTest {
        val snapshots = newSnapshots()
        val failing = FailingSnapshotStore(snapshots)
        val queue = DurablePendingWriteQueue(failing, "Row")
        queue.enqueue(write("1"))

        failing.failWrites = true
        assertFailsWith<IllegalStateException> { queue.enqueue(write("2")) }

        assertEquals(listOf("1"), queue.pending().map { it.id }, "what a screen shows must be what survives a reload")
        assertEquals(listOf("1"), DurablePendingWriteQueue(snapshots, "Row").pending().map { it.id })
    }

    @Test
    fun shouldSurfaceAFullStorageAsATypedErrorAndChangeNothing() = runTest {
        val snapshots = newSnapshots()
        val failing = FailingSnapshotStore(snapshots)
        val queue = DurablePendingWriteQueue(failing, "Row")
        queue.enqueue(write("1"))
        failing.failWrites = true
        failing.failure = DurableStorageException(DurableStorageFailure.QUOTA_EXCEEDED, "the quota is used up")

        val refused = assertFailsWith<DurableStorageException> { queue.enqueue(write("2")) }

        assertEquals(DurableStorageFailure.QUOTA_EXCEEDED, refused.failure)
        assertEquals(listOf("1"), queue.pending().map { it.id }, "a refused write must not appear half done")
        failing.failWrites = false
        queue.enqueue(write("2"))
        assertEquals(listOf("1", "2"), DurablePendingWriteQueue(snapshots, "Row").pending().map { it.id })
    }

    // ---- several tabs over one storage -------------------------------------------------------------------------

    @Test
    fun shouldKeepEveryTabsChangesToTheSameEntityInOrderWhenTheyAlternate() =
        runTest(timeout = TEST_TIMEOUT) {
            val snapshots = newSnapshots()
            val tabA = DurablePendingWriteQueue(snapshots, "Row")
            val tabB = DurablePendingWriteQueue(snapshots, "Row")

            tabA.enqueue(write("1"))
            tabB.enqueue(write("2"))
            tabA.enqueue(write("3"))
            tabB.enqueue(write("4"))

            val expected = listOf("1", "2", "3", "4")
            assertEquals(expected, tabA.pending().map { it.id })
            assertEquals(expected, tabB.pending().map { it.id })
            assertEquals(expected, DurablePendingWriteQueue(snapshots, "Row").pending().map { it.id })
        }

    @Test
    fun shouldLoseNoChangeWhenTwoTabsQueueAtTheSameTime() =
        runTest(timeout = TEST_TIMEOUT) {
            val snapshots = newSnapshots()
            val tabA = DurablePendingWriteQueue(snapshots, "Row")
            val tabB = DurablePendingWriteQueue(snapshots, "Row")

            coroutineScope {
                launch { repeat(CONCURRENT_WRITES) { tabA.enqueue(write("a$it")) } }
                launch { repeat(CONCURRENT_WRITES) { tabB.enqueue(write("b$it")) } }
            }

            val ids = DurablePendingWriteQueue(snapshots, "Row").pending().map { it.id }
            assertEquals(2 * CONCURRENT_WRITES, ids.size)
            assertEquals(
                (0 until CONCURRENT_WRITES).map { "a$it" },
                ids.filter { it.startsWith("a") },
                "each tab in order",
            )
            assertEquals(
                (0 until CONCURRENT_WRITES).map { "b$it" },
                ids.filter { it.startsWith("b") },
                "each tab in order",
            )
        }

    @Test
    fun shouldCoalesceAcrossTabsAndKeepTheFirstBaseVersion() =
        runTest(timeout = TEST_TIMEOUT) {
            val snapshots = newSnapshots()
            val tabA = DurablePendingWriteQueue(snapshots, "Row")
            val tabB = DurablePendingWriteQueue(snapshots, "Row")
            tabA.enqueue(PendingWrite("Row", "1", PendingWriteKind.UPDATE, "a", baseVersion = "v1"))
            tabA.enqueue(write("2", PendingWriteKind.SAVE))

            tabB.enqueue(PendingWrite("Row", "1", PendingWriteKind.DELETE, baseVersion = "v9"))
            tabB.enqueue(write("2", PendingWriteKind.UPDATE, "edited"))

            assertEquals(
                listOf(
                    PendingWrite("Row", "1", PendingWriteKind.DELETE, baseVersion = "v1"),
                    PendingWrite("Row", "2", PendingWriteKind.SAVE, "edited"),
                ),
                tabA.pending().withoutKeys(),
            )
        }

    @Test
    fun shouldCountAttemptsFromBothTabs() =
        runTest(timeout = TEST_TIMEOUT) {
            val snapshots = newSnapshots()
            val tabA = DurablePendingWriteQueue(snapshots, "Row")
            val tabB = DurablePendingWriteQueue(snapshots, "Row")
            tabA.enqueue(write("1"))

            tabA.recordFailure(write("1"))
            tabB.recordFailure(write("1"))

            assertEquals(2, tabA.pending().single().attempts)
        }

    @Test
    fun shouldKeepEntityRowsLinksAndIdentitiesOfTwoTabs() =
        runTest(timeout = TEST_TIMEOUT) {
            val snapshots = newSnapshots()
            val rowsA = items(snapshots)
            val rowsB = items(snapshots)
            coroutineScope {
                launch { repeat(CONCURRENT_WRITES) { rowsA.put(Item("a$it", "x")) } }
                launch { repeat(CONCURRENT_WRITES) { rowsB.put(Item("b$it", "y")) } }
                launch { repeat(CONCURRENT_WRITES) { DurableLocalIdMap(snapshots).expect("l$it") } }
                launch { repeat(CONCURRENT_WRITES) { DurableLinkStore(snapshots, "T").add("r", "o$it", "t") } }
                launch { repeat(CONCURRENT_WRITES) { DurableLinkStore(snapshots, "T").add("r", "p$it", "t") } }
            }

            assertEquals(2 * CONCURRENT_WRITES, items(snapshots).findAll().size)
            assertEquals(CONCURRENT_WRITES, DurableLocalIdMap(snapshots).entries().size)
            assertEquals(2 * CONCURRENT_WRITES, DurableLinkStore(snapshots, "T").all("r").size)
        }

    @Test
    fun shouldShowATabTheChangesAnotherTabMade() =
        runTest(timeout = TEST_TIMEOUT) {
            val snapshots = newSnapshots()
            val tabA = DurablePendingWriteQueue(snapshots, "Row")
            val tabB = DurablePendingWriteQueue(snapshots, "Row")
            assertEquals(0, tabB.observePendingCount().first())

            val seen = async { tabB.observePendingCount().first { it == 1 } }
            tabA.enqueue(write("1"))

            assertEquals(1, seen.await(), "an open screen must follow the other tab")
            assertEquals(1, tabB.pending().size, "a read must not use a cached view of the other tab's queue")
        }

    @Test
    fun shouldLetOnlyOneTabDrainTheQueueAtATime() =
        runTest(timeout = TEST_TIMEOUT) {
            val snapshots = newSnapshots()
            val tabA = DurablePendingWriteQueue(snapshots, "Row")
            val tabB = DurablePendingWriteQueue(snapshots, "Row")
            val release = CompletableDeferred<Unit>()
            val started = CompletableDeferred<Unit>()

            val first = async {
                tabA.exclusiveDrain {
                    started.complete(Unit)
                    release.await()
                    "drained"
                }
            }
            started.await()
            val second = tabB.exclusiveDrain { "must not run" }
            release.complete(Unit)

            assertEquals("drained", first.await())
            assertNull(second, "the second tab skips while the first drains")
            assertEquals("again", tabB.exclusiveDrain { "again" }, "the next cycle is free once the first ended")
        }

    @Test
    fun shouldPushEachChangeOnceWhenTwoTabsSyncTogether() =
        runTest(timeout = TEST_TIMEOUT) {
            val snapshots = newSnapshots()
            val queueA = DurablePendingWriteQueue(snapshots, "Row")
            val queueB = DurablePendingWriteQueue(snapshots, "Row")
            queueA.enqueue(write("1"))
            queueA.enqueue(write("2"))
            val pushed = mutableListOf<String>()
            val entered = CompletableDeferred<Unit>()
            val release = CompletableDeferred<Unit>()
            fun engine(queue: PendingWriteQueue) =
                SyncEngine(
                    store = InMemoryEntityStore<Item> { it.id },
                    queue = queue,
                    push = {
                        pushed.add(it.id)
                        entered.complete(Unit)
                        release.await()
                        queue.remove(it)
                    },
                    pull = { emptyList() },
                )

            val first = async { engine(queueA).sync() }
            entered.await()
            val skipped = engine(queueB).sync()
            release.complete(Unit)

            assertEquals(SyncState.Synced, first.await())
            assertEquals(
                SyncState.Pending(2, 0),
                skipped,
                "a tab that is not the drainer reports the queue and pushes nothing",
            )
            assertEquals(listOf("1", "2"), pushed, "each change was sent exactly once")
        }

    @Test
    fun shouldChangeNothingWhenTheStoredSnapshotCannotBeRead() = runTest {
        val snapshots = newSnapshots()
        val key = DurablePendingWriteQueue.snapshotKey("Row")
        snapshots.write(key, "{ this is not a queue")
        val queue = DurablePendingWriteQueue(snapshots, "Row")

        assertFails { queue.enqueue(write("1")) }

        assertEquals("{ this is not a queue", snapshots.read(key), "a defect while changing must not overwrite storage")
    }

    // ---- the identity map ------------------------------------------------------------------------------------

    @Test
    fun shouldRememberExpectedAndResolvedIdentitiesAcrossAReload() = runTest {
        val snapshots = newSnapshots()
        val ids = DurableLocalIdMap(snapshots)
        ids.expect("local-1")
        ids.expect("local-2")
        ids.resolve("local-2", "server-2")
        ids.expect("local-2")

        val reloaded = DurableLocalIdMap(snapshots)

        assertEquals(mapOf("local-1" to null, "local-2" to "server-2"), reloaded.entries())
        assertEquals("server-2", reloaded.resolveId("local-2"))
        assertFailsWith<SyncDeferred> { reloaded.targetOf("local-1") }
    }

    @Test
    fun shouldForgetEveryIdentityWhenCleared() = runTest {
        val snapshots = newSnapshots()
        val ids = DurableLocalIdMap(snapshots)
        ids.expect("local-1")

        ids.clear()

        assertEquals(emptyMap(), DurableLocalIdMap(snapshots).entries())
    }

    // ---- the entity store ------------------------------------------------------------------------------------

    @Serializable private data class Item(val id: String, val name: String)

    private companion object {
        val TEST_TIMEOUT = 20.seconds
        const val CONCURRENT_WRITES = 15
    }

    private fun items(snapshots: DurableSnapshotStore, entity: String = "Item") =
        DurableEntityStore(snapshots, entity, Item.serializer()) { it.id }

    @Test
    fun shouldKeepRowsAcrossAReloadInInsertionOrderAndKeepAReplacedRowsPlace() = runTest {
        val snapshots = newSnapshots()
        val store = items(snapshots)
        store.putAll(listOf(Item("a", "one"), Item("b", "two"), Item("c", "three")))
        store.put(Item("a", "uno"))

        val reloaded = items(snapshots)

        assertEquals(listOf("a" to "uno", "b" to "two", "c" to "three"), reloaded.findAll().map { it.id to it.name })
        assertEquals(Item("b", "two"), reloaded.findById("b"))
        assertNull(reloaded.findById("zzz"))
        assertEquals(3, reloaded.observeAll().first().size)
        assertEquals(Item("c", "three"), reloaded.observeById("c").first())
    }

    @Test
    fun shouldReplaceRemoveAndClearDurably() = runTest {
        val snapshots = newSnapshots()
        val store = items(snapshots)
        store.putAll(listOf(Item("a", "1"), Item("b", "2"), Item("c", "3")))
        store.removeById("a")
        store.removeAllExcept(setOf("b"))
        assertEquals(listOf("b"), items(snapshots).findAll().map { it.id })

        store.replaceAll(listOf(Item("x", "9"), Item("y", "8")))
        assertEquals(listOf("x", "y"), items(snapshots).findAll().map { it.id })

        store.clear()
        assertEquals(emptyList(), items(snapshots).findAll())
    }

    @Test
    fun shouldKeepEntityStoresApart() = runTest {
        val snapshots = newSnapshots()
        items(snapshots, "Item").put(Item("a", "1"))
        items(snapshots, "Other").put(Item("z", "2"))

        assertEquals(listOf("a"), items(snapshots, "Item").findAll().map { it.id })
        assertEquals(listOf("z"), items(snapshots, "Other").findAll().map { it.id })
    }

    // ---- the link store --------------------------------------------------------------------------------------

    @Test
    fun shouldKeepLinksAcrossAReload() = runTest {
        val snapshots = newSnapshots()
        val links = DurableLinkStore(snapshots, "Track")
        links.add("tags", "t1", "x")
        links.add("tags", "t1", "y")
        links.add("tags", "t2", "x")
        links.remove("tags", "t1", "y")
        links.replaceAll("moods", mapOf("t1" to setOf("calm"), "t3" to emptySet()))

        val reloaded = DurableLinkStore(snapshots, "Track")

        assertEquals(mapOf("t1" to setOf("x"), "t2" to setOf("x")), reloaded.all("tags"))
        assertEquals(mapOf("t1" to setOf("calm")), reloaded.observeAll("moods").first())
        reloaded.clear()
        assertEquals(emptyMap(), DurableLinkStore(snapshots, "Track").all("tags"))
    }

    @Test
    fun shouldRoundTripATextSnapshot() = runTest {
        val snapshots = newSnapshots()
        assertNull(snapshots.read("k"))

        snapshots.write("k", "v1")
        snapshots.write("k", "v2 é \"quoted\"")
        assertEquals("v2 é \"quoted\"", snapshots.read("k"))

        snapshots.delete("k")
        assertNull(snapshots.read("k"))
    }
}

/** A snapshot store whose writes can be made to fail, standing in for a full or blocked browser database. */
class FailingSnapshotStore(private val delegate: DurableSnapshotStore) : DurableSnapshotStore {

    var failWrites: Boolean = false

    /** What a refused write throws; a plain defect unless a test says the storage reported a typed failure. */
    var failure: Throwable = IllegalStateException("the browser database refused the write")

    override val changes = delegate.changes

    override suspend fun read(key: String): String? = delegate.read(key)

    override suspend fun write(key: String, value: String) {
        if (failWrites) throw failure
        delegate.write(key, value)
    }

    override suspend fun delete(key: String) = delegate.delete(key)

    override suspend fun update(key: String, transform: (stored: String?) -> String?): String? {
        if (failWrites) throw failure
        return delegate.update(key, transform)
    }

    override suspend fun <T : Any> exclusive(name: String, block: suspend () -> T): T? = delegate.exclusive(name, block)
}
