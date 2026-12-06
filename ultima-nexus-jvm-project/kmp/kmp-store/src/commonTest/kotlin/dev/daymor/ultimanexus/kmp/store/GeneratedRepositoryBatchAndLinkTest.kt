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

import dev.daymor.ultimanexus.kmp.client.KmpBulkError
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest

/**
 * Batch sync and queued relationship links, driven through a real generated repository: a run of creates reaches the
 * server in one request, each create learns its own server identity, and a link names rows that may exist only here.
 */
class GeneratedRepositoryBatchAndLinkTest {

    private val offline = KmpClientException("offline")

    private fun ticket(title: String) = TicketRequest(title = title)

    @Test
    fun shouldSendAllQueuedCreatesInOneRequest() = runTest {
        val client = TicketClient()
        val repository = TicketOfflineRepository(client)
        repeat(3) { repository.save(ticket("t$it")) }

        val state = repository.sync()

        assertEquals(SyncState.Synced, state)
        assertEquals(1, client.bulkRequests.size, "three creates must not cost three requests")
        assertEquals(listOf("t0", "t1", "t2"), client.saved.map { it.title })
        assertEquals(0, repository.observePendingCount().first())
    }

    @Test
    fun shouldSendTheLocalIdentitiesAsTheNamesOfTheItems() = runTest {
        val client = TicketClient()
        val repository = TicketOfflineRepository(client)
        repository.save(ticket("a"), "local-a")
        repository.save(ticket("b"), "local-b")

        repository.sync()

        assertEquals(listOf("local-a", "local-b"), client.bulkRequests.single().second)
    }

    @Test
    fun shouldGiveEachCreateItsOwnServerIdentityWhateverOrderTheAnswerIsIn() = runTest {
        val client = TicketClient().also { it.reverseOutcomes = true }
        val repository = TicketOfflineRepository(client)
        val first = repository.save(ticket("a"))
        val second = repository.save(ticket("b"))

        repository.sync()

        assertEquals("server-1", repository.resolveId(first))
        assertEquals("server-2", repository.resolveId(second))
    }

    @Test
    fun shouldReadTheAnswerByPositionWhenTheServerEchoesNoNames() = runTest {
        val client = TicketClient().also { it.dropClientIds = true }
        val repository = TicketOfflineRepository(client)
        val first = repository.save(ticket("a"))
        val second = repository.save(ticket("b"))

        repository.sync()

        assertEquals("server-1", repository.resolveId(first))
        assertEquals("server-2", repository.resolveId(second))
    }

    @Test
    fun shouldKeepOnlyTheRefusedCreateQueuedAndReportTheFailure() = runTest {
        val client =
            TicketClient().also {
                it.refuse = { body -> if (body.title == "bad") KmpBulkError(title = "Invalid", status = 422) else null }
            }
        val repository = TicketOfflineRepository(client)
        repository.save(ticket("good-1"))
        repository.save(ticket("bad"))
        repository.save(ticket("good-2"))

        val state = repository.sync()

        assertEquals(listOf("good-1", "good-2"), client.saved.map { it.title })
        assertEquals(1, repository.observePendingCount().first(), "the refused create waits for another attempt")
        assertIs<SyncState.Failed>(state)
        assertEquals(KmpFailureKind.INVALID, state.failure.kind)
    }

    @Test
    fun shouldSendACreateAndTheCreateNamingItInOneCycle() = runTest {
        val client = TicketClient()
        val repository = TicketOfflineRepository(client)
        val parent = repository.save(ticket("parent"))
        repository.save(TicketRequest(title = "child", parent = KmpReference(parent)))
        repository.save(ticket("other"))

        val state = repository.sync()

        assertEquals(SyncState.Synced, state)
        assertEquals("server-1", client.saved.first { it.title == "child" }.parent?.id)
    }

    @Test
    fun shouldCutALongQueueIntoRequestsOfTheBatchSize() = runTest {
        val client = TicketClient()
        val repository = TicketOfflineRepository(client, batchSize = 2)
        repeat(5) { repository.save(ticket("t$it")) }

        repository.sync()

        assertEquals(listOf(2, 2), client.bulkRequests.map { it.first.size })
        assertEquals(5, client.saved.size)
    }

    @Test
    fun shouldKeepEveryCreateQueuedWhenTheWholeRequestFails() = runTest {
        val repository = TicketOfflineRepository(TicketClient(failure = offline))
        repeat(3) { repository.save(ticket("t$it")) }

        val state = repository.sync()

        assertIs<SyncState.Failed>(state)
        assertEquals(3, repository.observePendingCount().first())
    }

    @Test
    fun shouldQueueALinkAndSendItWithTheIdsOfRowsTheServerAlreadyHas() = runTest {
        val client = TicketClient()
        val repository = TicketOfflineRepository(client)

        repository.linkLabels("ticket-1", "label-1")
        repository.unlinkLabels("ticket-1", "label-2")
        val state = repository.sync()

        assertEquals(SyncState.Synced, state)
        assertEquals(listOf("ticket-1" to "label-1"), client.linked)
        assertEquals(listOf("ticket-1" to "label-2"), client.unlinked)
    }

    @Test
    fun shouldLinkARowCreatedHereBeforeTheServerHasSeenIt() = runTest {
        val client = TicketClient()
        val repository = TicketOfflineRepository(client)
        val created = repository.save(ticket("new"))
        repository.linkLabels(created, "label-1")

        val state = repository.sync()

        assertEquals(SyncState.Synced, state)
        assertEquals(listOf("server-1" to "label-1"), client.linked, "the owner must be named by the server's identity")
    }

    @Test
    fun shouldLinkTwoRowsThatBothExistOnlyHere() = runTest {
        val ids = InMemoryLocalIdMap()
        val tickets = TicketOfflineRepository(TicketClient(), ids = ids)
        val labelClient = TicketClient().also { it.saveAnswer = { _ -> TicketResponse(id = "label-9") } }
        val labels = TicketOfflineRepository(labelClient, ids = ids)
        val ownerId = tickets.save(ticket("owner"))
        val labelId = labels.save(ticket("label"))
        val client = TicketClient()
        val linking = TicketOfflineRepository(client, queue = InMemoryPendingWriteQueue(), ids = ids)
        linking.linkLabels(ownerId, labelId)

        val early = linking.sync()
        val linkedEarly = client.linked.toList()
        tickets.sync()
        labels.sync()
        val late = linking.sync()

        assertEquals(SyncState.Pending(1, 0), early, "a link waits for both creates and that is not a failure")
        assertEquals(emptyList(), linkedEarly)
        assertEquals(SyncState.Synced, late)
        assertEquals(listOf("server-1" to "label-9"), client.linked)
    }

    @Test
    fun shouldSendOnlyTheLaterIntentOfALinkedThenUnlinkedPair() = runTest {
        val client = TicketClient()
        val repository = TicketOfflineRepository(client)

        repository.linkLabels("ticket-1", "label-1")
        repository.unlinkLabels("ticket-1", "label-1")
        repository.sync()

        assertEquals(emptyList(), client.linked)
        assertEquals(listOf("ticket-1" to "label-1"), client.unlinked)
    }

    @Test
    fun shouldKeepALinkQueuedAndRetryItWhenTheServerRefusesIt() = runTest {
        val refusal = KmpClientException("conflict", failure = KmpFailure(KmpFailureKind.CONFLICT, "409"), status = 409)
        val client = TicketClient(failure = refusal)
        val repository = TicketOfflineRepository(client)
        repository.linkLabels("ticket-1", "label-1")

        val state = repository.sync()

        assertIs<SyncState.Failed>(state, "a link has no version to lose, so a refusal is a failure, not a conflict")
        assertEquals(emptyList(), repository.conflicts.value)
        assertEquals(1, repository.observePendingCount().first())
    }
}
