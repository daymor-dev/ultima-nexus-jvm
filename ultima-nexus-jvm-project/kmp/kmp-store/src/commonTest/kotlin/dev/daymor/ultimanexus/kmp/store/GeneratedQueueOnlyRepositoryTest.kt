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
import dev.daymor.ultimanexus.kmp.store.generated.PlayEventClient
import dev.daymor.ultimanexus.kmp.store.generated.PlayEventOfflineRepository
import dev.daymor.ultimanexus.kmp.store.generated.PlayEventRequest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest

/**
 * The write-only repository of an append-only entity, driven as generated: events are queued, sent in batches, and
 * nothing is ever pulled or kept.
 */
class GeneratedQueueOnlyRepositoryTest {

    private fun play(track: String) = PlayEventRequest(track = track, playedAt = 1L)

    @Test
    fun shouldQueueEventsDurablyAndReportThemPending() = runTest {
        val repository = PlayEventOfflineRepository(PlayEventClient(failure = KmpClientException("offline")))

        repository.save(play("a"))
        repository.save(play("b"))

        assertEquals(2, repository.observePendingCount().first())
    }

    @Test
    fun shouldSendHundredsOfEventsInAFewRequestsAndEmptyTheQueue() = runTest {
        val client = PlayEventClient()
        val repository = PlayEventOfflineRepository(client)
        repeat(120) { repository.save(play("track-$it")) }

        val state = repository.sync()

        assertEquals(SyncState.Synced, state)
        assertEquals(120, client.saved.size)
        assertEquals(3, client.requests, "120 events at 50 per request is three requests")
        assertEquals(0, repository.observePendingCount().first())
    }

    @Test
    fun shouldKeepTheEventsWhenTheConnectionIsDownAndSendThemLater() = runTest {
        val client = PlayEventClient(failure = KmpClientException("offline"))
        val repository = PlayEventOfflineRepository(client)
        repeat(3) { repository.save(play("t$it")) }
        val down = repository.sync()

        client.failure = null
        val up = repository.sync()

        assertIs<SyncState.Failed>(down)
        assertEquals(SyncState.Synced, up)
        assertEquals(3, client.saved.size)
    }

    @Test
    fun shouldRetainOnlyTheEventTheServerRefusedAndGiveItUpAfterTheCeiling() = runTest {
        val client = PlayEventClient()
        val repository = PlayEventOfflineRepository(client)
        repository.save(play("a"))
        repository.save(play(PlayEventClient.REFUSED))
        repository.save(play("c"))

        repeat(3) { repository.sync() }
        val state = repository.sync()

        assertEquals(listOf("a", "c"), client.saved.map { it.track })
        assertEquals(SyncState.Pending(0, 1), state, "the refused event is reported as given up")
        repository.discardStuck()
        assertEquals(0, repository.observePendingCount().first())
    }

    @Test
    fun shouldKeepTheQueueAcrossARestartThroughTheQueueItWasGiven() = runTest {
        val queue = InMemoryPendingWriteQueue()
        val ids = InMemoryLocalIdMap()
        val before = PlayEventOfflineRepository(PlayEventClient(failure = KmpClientException("offline")), queue, ids)
        before.save(play("a"))

        val client = PlayEventClient()
        val state = PlayEventOfflineRepository(client, queue, ids).sync()

        assertEquals(SyncState.Synced, state)
        assertEquals(listOf("a"), client.saved.map { it.track })
    }

    @Test
    fun shouldForgetEveryQueuedEventOnSignOut() = runTest {
        val repository = PlayEventOfflineRepository(PlayEventClient(failure = KmpClientException("offline")))
        repository.save(play("a"))

        repository.forgetLocalData()

        assertEquals(0, repository.observePendingCount().first())
    }
}
