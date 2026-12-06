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
import dev.daymor.ultimanexus.kmp.client.KmpReference
import dev.daymor.ultimanexus.kmp.store.generated.TicketClient
import dev.daymor.ultimanexus.kmp.store.generated.TicketOfflineRepository
import dev.daymor.ultimanexus.kmp.store.generated.TicketRequest
import dev.daymor.ultimanexus.kmp.store.generated.TicketResponse
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest

/**
 * The durable stores wired into a real generated repository: what a person queues offline survives the page being
 * reopened (new store instances over the same snapshots) and is then sent, in order, with the identity the server gave
 * the create. Run over memory on every target and over IndexedDB in the browser.
 */
abstract class GeneratedRepositoryDurableContract {

    /** A fresh, empty snapshot store; every call returns a distinct one. */
    protected abstract fun newSnapshots(): DurableSnapshotStore

    /** Opens the same storage again as a reloaded page would: new connection, same data. */
    protected abstract fun reopen(snapshots: DurableSnapshotStore): DurableSnapshotStore

    private val offline = KmpClientException("offline")

    private fun repository(client: TicketClient, snapshots: DurableSnapshotStore) =
        TicketOfflineRepository(
            client = client,
            store = DurableEntityStore(snapshots, "Ticket", TicketResponse.serializer()) { it.id.orEmpty() },
            queue = DurablePendingWriteQueue(snapshots, "Ticket"),
            ids = DurableLocalIdMap(snapshots),
            links = DurableLinkStore(snapshots, "Ticket"),
        )

    @Test
    fun shouldSendWhatWasQueuedOfflineAfterThePageWasReopened() = runTest {
        val snapshots = newSnapshots()
        val before = repository(TicketClient(failure = offline), snapshots)
        val playlist = before.save(TicketRequest(title = "playlist"))
        before.save(TicketRequest(title = "entry", parent = KmpReference(playlist)))
        before.update(TicketRequest(title = "playlist renamed"), playlist)

        val client = TicketClient()
        val after = repository(client, reopen(snapshots))
        assertEquals(2, after.observePendingCount().first(), "the queue came back from storage")
        val state = after.sync()

        assertEquals(SyncState.Synced, state)
        assertEquals(listOf("playlist renamed", "entry"), client.saved.map { it.title }, "oldest first, coalesced")
        assertEquals("server-1", client.saved[1].parent?.id, "the identity map came back too")
        assertEquals("server-1", after.resolveId(playlist))
    }

    @Test
    fun shouldKeepServerRowsAndLinksAcrossAReopen() = runTest {
        val snapshots = newSnapshots()
        val client = TicketClient(listed = listOf(TicketResponse(id = "1", title = "a", version = 2)))
        repository(client, snapshots).sync()

        val reopened = repository(TicketClient(failure = offline), reopen(snapshots))

        assertEquals(listOf("a"), reopened.findAll().map { it.title }, "offline after a reload still shows the rows")
        assertIs<SyncState.Failed>(reopened.sync())
    }

    @Test
    fun shouldPushOnceWhenTwoTabsOfOneRepositorySyncTogether() = runTest {
        val snapshots = newSnapshots()
        val client = TicketClient()
        val tabA = repository(client, snapshots)
        val tabB = repository(client, reopen(snapshots))
        tabA.save(TicketRequest(title = "one"))
        tabB.save(TicketRequest(title = "two"))

        val states = coroutineScope { listOf(async { tabA.sync() }, async { tabB.sync() }).awaitAll() }

        assertEquals(
            listOf("one", "two"),
            client.saved.map { it.title.orEmpty() }.sorted(),
            "both tabs' work reached the server",
        )
        assertEquals(2, client.saved.size, "and was sent once")
        assertEquals(true, SyncState.Synced in states, "the tab that drained reports a synced queue")
        assertEquals(SyncState.Synced, tabB.sync())
    }
}
