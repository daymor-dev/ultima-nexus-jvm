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
import dev.daymor.ultimanexus.kmp.store.generated.TicketClient
import dev.daymor.ultimanexus.kmp.store.generated.TicketOfflineRepository
import dev.daymor.ultimanexus.kmp.store.generated.TicketRequest
import dev.daymor.ultimanexus.kmp.store.generated.TicketResponse
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest

/**
 * Queued writes visible on the device, driven through a real generated repository: a row created in a tunnel is a row
 * at once, the server's row replaces it on sync, and a change the server refuses stays visible until it is discarded.
 */
class GeneratedRepositoryOptimisticTest {

    private val noRoute = KmpClientException("no route", KmpFailure(KmpFailureKind.OFFLINE, "no route"))

    private val refusal = KmpClientException("invalid", KmpFailure(KmpFailureKind.INVALID, "invalid"))

    private suspend fun storedRow(client: TicketClient, repository: TicketOfflineRepository) {
        client.listed = listOf(TicketResponse(id = "1", title = "stored", priority = 1, version = 4))
        repository.sync()
    }

    @Test
    fun shouldShowARowCreatedOfflineAtOnce() = runTest {
        val repository = TicketOfflineRepository(TicketClient(failure = noRoute))

        val id = repository.save(TicketRequest(title = "created in a tunnel", priority = 2))

        val row = repository.findById(id)
        assertEquals("created in a tunnel", row?.title)
        assertEquals(2, row?.priority)
        assertEquals(listOf(id), repository.findAll().map { it.id })
        assertEquals(listOf(id), repository.observeAll().first().map { it.id })
        assertEquals(id, repository.observeById(id).first()?.id)
    }

    @Test
    fun shouldReplaceTheLocalRowWithTheServersWhenItSyncs() = runTest {
        val client = TicketClient()
        val repository = TicketOfflineRepository(client)
        val local = repository.save(TicketRequest(title = "created offline"))
        client.listed = listOf(TicketResponse(id = "server-1", title = "created offline", version = 0))

        val state = repository.sync()

        assertEquals(SyncState.Synced, state)
        assertEquals(listOf("server-1"), repository.findAll().map { it.id }, "one row, under the server's identity")
        assertEquals("server-1", repository.resolveId(local))
    }

    @Test
    fun shouldShowAnEditOverTheStoredRowWhileTheServerHasNotSeenIt() = runTest {
        val client = TicketClient()
        val repository = TicketOfflineRepository(client)
        storedRow(client, repository)
        client.failure = noRoute

        repository.update(TicketRequest(title = "reordered"), "1")

        val row = repository.findById("1")
        assertEquals("reordered", row?.title)
        assertEquals(4, row?.version, "the fields the edit does not carry keep the row's values")
    }

    @Test
    fun shouldHideADeletedRowAndKeepItHiddenAfterAPullThatStillHasIt() = runTest {
        val client = TicketClient()
        val repository = TicketOfflineRepository(client)
        storedRow(client, repository)
        client.failure = noRoute

        repository.delete("1")

        assertTrue(repository.findAll().isEmpty())
    }

    @Test
    fun shouldMarkTheRowsWhoseWritesHaveNotReachedTheServer() = runTest {
        val client = TicketClient(failure = noRoute)
        val repository = TicketOfflineRepository(client)

        val id = repository.save(TicketRequest(title = "waiting"))

        assertEquals(setOf(id), repository.observeUnsyncedIds().first())
        assertEquals(emptySet(), repository.observeRefusedIds().first())
    }

    @Test
    fun shouldKeepARefusedCreateVisibleAndFlaggedUntilItIsDiscarded() = runTest {
        val repository = TicketOfflineRepository(TicketClient(failure = refusal), maxAttempts = 2)
        val id = repository.save(TicketRequest(title = "refused"))

        repeat(3) { repository.sync() }

        assertEquals(setOf(id), repository.observeRefusedIds().first(), "the user is told this one will not send")
        assertEquals(listOf(id), repository.findAll().map { it.id }, "and keeps seeing it, to decide")

        repository.discardStuck()

        assertTrue(repository.findAll().isEmpty(), "discarding rolls the row back")
        assertNull(repository.findById(id))
    }
}
