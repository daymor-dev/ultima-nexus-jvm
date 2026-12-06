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
import dev.daymor.ultimanexus.kmp.client.KmpReference
import dev.daymor.ultimanexus.kmp.store.generated.TicketClient
import dev.daymor.ultimanexus.kmp.store.generated.TicketOfflineRepository
import dev.daymor.ultimanexus.kmp.store.generated.TicketRequest
import dev.daymor.ultimanexus.kmp.store.generated.TicketResponse
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlinx.coroutines.test.runTest

/**
 * The offline sync core, driven through a real generated repository: a write queued behind a create that has not
 * reached the server, a change that carries the version it was based on, and the outcome when two devices edit one row.
 */
class GeneratedRepositoryOfflineSyncTest {

    private val offline = KmpClientException("offline")

    @Test
    fun shouldReturnTheIdentityAnOfflineCreateWasQueuedUnder() = runTest {
        val repository = TicketOfflineRepository(TicketClient(failure = offline))

        val id = repository.save(TicketRequest(title = "playlist"))

        assertNotEquals("", id, "a screen needs the identity to name the row before the server has seen it")
    }

    @Test
    fun shouldSendAWriteQueuedBehindACreateWithTheIdentityTheServerGaveTheCreate() = runTest {
        val client = TicketClient()
        val repository = TicketOfflineRepository(client)
        val playlist = repository.save(TicketRequest(title = "playlist"))
        repository.save(TicketRequest(title = "entry", parent = KmpReference(playlist)))

        val state = repository.sync()

        assertEquals(SyncState.Synced, state)
        assertEquals("server-1", client.saved[1].parent?.id, "the entry must name the playlist the server created")
        assertEquals("server-1", repository.resolveId(playlist))
    }

    @Test
    fun shouldPostponeADependentWriteInAnotherRepositoryUntilItsParentWasPushed() = runTest {
        val ids = InMemoryLocalIdMap()
        val playlistClient = TicketClient(failure = offline)
        val entryClient = TicketClient()
        val playlists = TicketOfflineRepository(playlistClient, ids = ids)
        val entries = TicketOfflineRepository(entryClient, ids = ids)
        val playlist = playlists.save(TicketRequest(title = "playlist"))
        entries.save(TicketRequest(title = "entry", parent = KmpReference(playlist)))

        val early = entries.sync()

        assertEquals(SyncState.Pending(1, 0), early, "waiting for the parent is not a failure")
        assertEquals(emptyList(), entryClient.saved, "a body naming an identity the server never saw must not be sent")

        playlistClient.failure = null
        playlists.sync()
        val late = entries.sync()

        assertEquals(SyncState.Synced, late)
        assertEquals("server-1", entryClient.saved.single().parent?.id)
    }

    @Test
    fun shouldKeepTheQueueAndTheIdentitiesAcrossARestart() = runTest {
        val queue = InMemoryPendingWriteQueue()
        val ids = InMemoryLocalIdMap()
        val store = InMemoryEntityStore<TicketResponse> { it.id.orEmpty() }
        val before = TicketOfflineRepository(TicketClient(failure = offline), store, queue, ids = ids)
        val playlist = before.save(TicketRequest(title = "playlist"))
        before.save(TicketRequest(title = "entry", parent = KmpReference(playlist)))

        val client = TicketClient()
        val after = TicketOfflineRepository(client, store, queue, ids = ids)
        val state = after.sync()

        assertEquals(SyncState.Synced, state)
        assertEquals(listOf("playlist", "entry"), client.saved.map { it.title }, "oldest first")
        assertEquals("server-1", client.saved[1].parent?.id)
    }

    @Test
    fun shouldStillSendACreateAsACreateWhenItWasEditedBeforeItWasSent() = runTest {
        val client = TicketClient()
        val repository = TicketOfflineRepository(client)
        val id = repository.save(TicketRequest(title = "first"))

        repository.update(TicketRequest(title = "second"), id)
        repository.sync()

        assertEquals(listOf("second"), client.saved.map { it.title })
        assertEquals(emptyList(), client.updated, "the server never saw the row, so it cannot be updated")
    }

    @Test
    fun shouldAddressALaterEditByTheIdentityTheServerGave() = runTest {
        val client = TicketClient()
        val repository = TicketOfflineRepository(client)
        val id = repository.save(TicketRequest(title = "first"))
        repository.sync()

        repository.update(TicketRequest(title = "second"), id)
        repository.sync()

        assertEquals(listOf("server-1"), client.updated.map { it.first })
    }

    @Test
    fun shouldSendTheVersionTheRowHadWhenItWasEditedAsIfMatch() = runTest {
        val client = TicketClient(listed = listOf(TicketResponse(id = "1", title = "a", version = 3)))
        val repository = TicketOfflineRepository(client)
        repository.sync()

        repository.update(TicketRequest(title = "b"), "1")
        repository.delete("1")
        repository.sync()

        assertEquals(
            listOf<String?>("3"),
            client.deletedIfMatch,
            "the delete superseded the edit but keeps its base version",
        )
        assertEquals(emptyList(), client.updatedIfMatch)
    }

    @Test
    fun shouldLetTheCallerNameTheBaseVersionItself() = runTest {
        val client = TicketClient(listed = listOf(TicketResponse(id = "1", title = "a", version = 3)))
        val repository = TicketOfflineRepository(client)
        repository.sync()

        repository.update(TicketRequest(title = "b"), "1", baseVersion = "2")
        repository.sync()

        assertEquals(listOf<String?>("2"), client.updatedIfMatch)
    }

    // A server that holds one row and refuses a write whose version is not the current one.
    private class Server {
        var title = "original"
        var version = 1L

        fun rows() = listOf(TicketResponse(id = "1", title = title, version = version))

        fun attach(client: TicketClient) {
            client.listed = rows()
            client.guardWrite = { _, ifMatch -> if (ifMatch != version.toString()) throw stale() }
        }

        fun accept(request: TicketRequest) {
            title = request.title.orEmpty()
            version++
        }

        private fun stale() =
            KmpClientException("precondition failed", KmpFailure(KmpFailureKind.CONFLICT), status = 412)
    }

    @Test
    fun shouldTellTheSecondDeviceItsEditLostAndOfferToApplyItAgain() = runTest {
        val server = Server()
        val clientA = TicketClient().also(server::attach)
        val clientB = TicketClient().also(server::attach)
        val deviceA = TicketOfflineRepository(clientA)
        val deviceB = TicketOfflineRepository(clientB)
        deviceA.sync()
        deviceB.sync()

        deviceA.update(TicketRequest(title = "renamed on A"), "1")
        deviceB.update(TicketRequest(title = "renamed on B"), "1")
        assertEquals(SyncState.Synced, deviceA.sync())
        server.accept(clientA.updated.single().second)
        server.attach(clientB)

        val lost = deviceB.sync()

        assertIs<SyncState.Conflicted>(lost)
        val conflict = deviceB.conflicts.value.single()
        assertEquals("renamed on A", conflict.serverRow?.title, "the server's version wins")
        assertEquals("renamed on A", deviceB.findById("1")?.title, "the store shows the winner")
        assertEquals(true, conflict.rejectedBody?.contains("renamed on B"), "what the user wrote is kept")
        assertEquals(emptyList(), clientB.updated, "the stale write never landed")

        deviceB.reapply(conflict)
        assertEquals(SyncState.Synced, deviceB.sync())
        assertEquals(listOf<String?>("2"), clientB.updatedIfMatch, "applied again over the version that won")
        assertEquals("renamed on B", clientB.updated.single().second.title)
    }

    @Test
    fun shouldBringTheRowBackWhenADeleteLostToAnEdit() = runTest {
        val server = Server()
        val clientA = TicketClient().also(server::attach)
        val clientB = TicketClient().also(server::attach)
        val deviceA = TicketOfflineRepository(clientA)
        val deviceB = TicketOfflineRepository(clientB)
        deviceA.sync()
        deviceB.sync()

        deviceA.update(TicketRequest(title = "edited"), "1")
        deviceB.delete("1")
        deviceA.sync()
        server.accept(clientA.updated.single().second)
        server.attach(clientB)

        deviceB.sync()

        assertEquals("edited", deviceB.findById("1")?.title, "the row the delete lost to is back")
        assertEquals(PendingWriteKind.DELETE, deviceB.conflicts.value.single().kind)
    }

    @Test
    fun shouldKeepAQueuedCreateThroughManySyncsWithoutAConnection() = runTest {
        val noRoute = KmpClientException("no route", KmpFailure(KmpFailureKind.OFFLINE, "no route"))
        val client = TicketClient(failure = noRoute)
        val repository = TicketOfflineRepository(client, maxAttempts = 2)
        repository.save(TicketRequest(title = "in a tunnel"))

        repeat(5) { repository.sync() }
        client.failure = null
        val state = repository.sync()

        assertEquals(SyncState.Synced, state, "connectivity failures must not use up the retry ceiling")
        assertEquals(listOf("in a tunnel"), client.saved.map { it.title })
    }

    @Test
    fun shouldGiveUpOnACreateTheServerRefusedAfterTheConfiguredCeiling() = runTest {
        val refusal = KmpClientException("invalid", KmpFailure(KmpFailureKind.INVALID, "invalid"))
        val repository = TicketOfflineRepository(TicketClient(failure = refusal), maxAttempts = 2)
        repository.save(TicketRequest(title = "bad"))

        repeat(3) { repository.sync() }
        val state = repository.sync()

        assertIs<SyncState.Failed>(state)
        assertEquals(1, state.abandoned, "refused twice, so abandoned rather than retried")
        assertEquals(0, state.count)
    }
}
