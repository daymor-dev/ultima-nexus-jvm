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

import dev.daymor.ultimanexus.kmp.client.KmpByteStream
import dev.daymor.ultimanexus.kmp.client.KmpClientRequest
import dev.daymor.ultimanexus.kmp.client.KmpClientTransport
import dev.daymor.ultimanexus.kmp.client.KmpResolvedRequest
import dev.daymor.ultimanexus.kmp.store.generated.OfflineData
import dev.daymor.ultimanexus.kmp.store.generated.PlayEventRequest
import dev.daymor.ultimanexus.kmp.store.generated.TicketOfflineOptions
import dev.daymor.ultimanexus.kmp.store.generated.TicketRequest
import dev.daymor.ultimanexus.kmp.store.generated.TicketResponse
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.KSerializer

/** A transport nothing is sent through: the stand-in clients the fixtures use never touch it. */
private object UnusedTransport : KmpClientTransport {

    override suspend fun send(request: KmpClientRequest) = error("not used")

    override suspend fun <T> sendForObject(request: KmpClientRequest, deserializer: KSerializer<T>): T? =
        error("not used")

    override suspend fun <T> sendForStream(request: KmpClientRequest, block: suspend (KmpByteStream) -> T): T =
        error("not used")

    override suspend fun resolve(request: KmpClientRequest): KmpResolvedRequest = error("not used")
}

/**
 * The checked-in copy of the generated `OfflineData`, run as generated: one bundle wiring every repository over one set
 * of stores. That the copy equals the template is pinned by `ComposeOfflineDataGeneratorTest`.
 */
class GeneratedOfflineDataTest {

    private val ticket = TicketRequest(title = "Printer on fire")

    private val play = PlayEventRequest(track = "a", playedAt = 1L)

    @Test
    fun shouldOpenEveryRepositoryOverTheFactorysStoresAndQueues() = runTest {
        val factory = InMemoryOfflineStoreFactory()
        val data = OfflineData.open(UnusedTransport, factory)

        data.ticket.save(ticket)
        data.playEvent.save(play)

        assertEquals(listOf("Ticket"), factory.pendingWrites("Ticket").pending().map { it.entity })
        assertEquals(listOf("PlayEvent"), factory.pendingWrites("PlayEvent").pending().map { it.entity })
    }

    @Test
    fun shouldShareOneIdentityMapAmongTheRepositories() = runTest {
        val factory = InMemoryOfflineStoreFactory()
        val data = OfflineData.open(UnusedTransport, factory)

        val first = data.ticket.save(ticket)
        val second = data.playEvent.save(play)

        assertEquals(setOf(first, second), factory.localIds().entries().keys)
    }

    @Test
    fun shouldSendEverythingQueuedWithOneSyncAll() = runTest {
        val data = OfflineData.open(UnusedTransport, InMemoryOfflineStoreFactory())
        data.ticket.save(ticket)
        data.playEvent.save(play)

        val state = data.syncAll()

        assertEquals(SyncState.Synced, state)
        assertEquals(0, data.ticket.observePendingCount().first())
        assertEquals(0, data.playEvent.observePendingCount().first())
    }

    @Test
    fun shouldReportWhatIsStillWaitingAcrossRepositories() = runTest {
        val data = OfflineData.open(UnusedTransport, InMemoryOfflineStoreFactory())
        data.ticket.save(ticket)
        data.playEvent.save(play)

        val pending = data.ticket.observePendingCount().first() + data.playEvent.observePendingCount().first()

        assertEquals(2, pending)
    }

    @Test
    fun shouldForgetRowsQueuedWritesAndIdentitiesOfEveryRepository() = runTest {
        val factory = InMemoryOfflineStoreFactory()
        val data = OfflineData.open(UnusedTransport, factory)
        data.ticket.save(ticket)
        data.playEvent.save(play)
        data.syncAll()
        data.ticket.save(ticket)

        data.forgetLocalData()

        assertEquals(0, data.ticket.findAll().size)
        assertEquals(0, factory.pendingWrites("Ticket").pending().size)
        assertEquals(0, factory.pendingWrites("PlayEvent").pending().size)
        assertTrue(factory.localIds().entries().isEmpty())
    }

    @Test
    fun shouldDismissConflictsWithoutAnyPending() = runTest {
        val data = OfflineData.open(UnusedTransport, InMemoryOfflineStoreFactory())

        data.dismissConflicts()

        assertTrue(data.ticket.conflicts.value.isEmpty())
    }

    @Test
    fun shouldKeepWhatWasQueuedAcrossARestartOnADurableFactory() = runTest {
        val snapshots = InMemorySnapshotStore()
        OfflineData.open(UnusedTransport, SnapshotOfflineStoreFactory(snapshots)).ticket.save(ticket)

        val reopened = OfflineData.open(UnusedTransport, SnapshotOfflineStoreFactory(snapshots))

        assertEquals(1, reopened.ticket.observePendingCount().first())
    }

    @Test
    fun shouldPullTheLinksOfEveryRowWithTheLinkPullGivenForThatEntity() = runTest {
        val asked = mutableListOf<Pair<String, List<String>>>()
        val options =
            TicketOfflineOptions(
                linkPull = { relation, owners ->
                    asked.add(relation to owners)
                    emptyMap()
                }
            )
        val data = OfflineData.open(UnusedTransport, InMemoryOfflineStoreFactory(), ticketOptions = options)

        data.syncAll()

        assertEquals(listOf("labels" to emptyList<String>()), asked, "one bulk read replaces the request per row")
    }

    @Test
    fun shouldReadLinksPerRowWhenNoLinkPullWasGiven() {
        assertNull(TicketOfflineOptions().linkPull)
    }

    @Test
    fun shouldDefaultEverySettingToTheRepositorysOwnDefault() {
        val options = TicketOfflineOptions()

        assertEquals(DEFAULT_SYNC_MAX_ATTEMPTS, options.maxAttempts)
        assertEquals(DEFAULT_SYNC_BATCH_SIZE, options.batchSize)
        assertEquals("3", options.versionOf(TicketResponse(id = "1", version = 3)))
        assertNull(options.versionOf(TicketResponse(id = "1")))
    }

    @Test
    fun shouldLeaveTheOtherRepositoriesOnTheirDefaultsWhenOneIsConfigured() = runTest {
        val options = TicketOfflineOptions(maxAttempts = 1, batchSize = 1)
        val data = OfflineData.open(UnusedTransport, InMemoryOfflineStoreFactory(), ticketOptions = options)
        data.playEvent.save(play)

        assertEquals(SyncState.Synced, data.syncAll())
    }
}
