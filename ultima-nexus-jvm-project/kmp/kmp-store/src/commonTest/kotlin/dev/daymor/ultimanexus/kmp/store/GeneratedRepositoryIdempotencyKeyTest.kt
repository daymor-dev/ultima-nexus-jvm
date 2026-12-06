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

import dev.daymor.ultimanexus.kmp.client.IDEMPOTENCY_KEY_REUSED_CODE
import dev.daymor.ultimanexus.kmp.client.KmpClientException
import dev.daymor.ultimanexus.kmp.client.KmpFailure
import dev.daymor.ultimanexus.kmp.client.KmpFailureKind
import dev.daymor.ultimanexus.kmp.client.KmpProblem
import dev.daymor.ultimanexus.kmp.store.generated.PlayEventClient
import dev.daymor.ultimanexus.kmp.store.generated.PlayEventOfflineRepository
import dev.daymor.ultimanexus.kmp.store.generated.PlayEventRequest
import dev.daymor.ultimanexus.kmp.store.generated.TicketClient
import dev.daymor.ultimanexus.kmp.store.generated.TicketOfflineRepository
import dev.daymor.ultimanexus.kmp.store.generated.TicketRequest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest

/**
 * The idempotency key as the generated repositories send it: the key minted when a write is queued reaches the client
 * on every attempt of that write, a different write gets a different key, and a key the server refuses as reused drops
 * the write.
 */
class GeneratedRepositoryIdempotencyKeyTest {

    private val offline = KmpClientException("offline", KmpFailure(KmpFailureKind.OFFLINE))

    private fun ticket(title: String) = TicketRequest(title = title)

    private fun keysOf(client: TicketClient, operation: String) =
        client.sentKeys.filter { it.first == operation }.map { it.second }

    @Test
    fun shouldSendTheSameKeyOnEveryAttemptOfACreate() = runTest {
        val client = TicketClient(failure = offline)
        val repository = TicketOfflineRepository(client)
        repository.save(ticket("a"))

        repository.sync()
        repository.sync()
        client.failure = null
        repository.sync()

        val keys = keysOf(client, "save")
        assertEquals(3, keys.size)
        assertNotNull(keys.first())
        assertEquals(1, keys.toSet().size, "a retry that changed the key could create the row twice")
    }

    @Test
    fun shouldSendADifferentKeyForEveryWrite() = runTest {
        val client = TicketClient()
        val repository = TicketOfflineRepository(client)
        val first = repository.save(ticket("a"))
        repository.update(ticket("edit"), "existing-1")
        repository.delete("existing-2")
        repository.linkLabels("existing-3", "label-1")

        repository.sync()

        val keys = client.sentKeys.map { it.second }
        assertEquals(
            setOf("update:existing-1", "delete:existing-2", "link:existing-3", "save"),
            client.sentKeys.map { it.first }.toSet(),
        )
        assertEquals(4, keys.toSet().size, "two writes sharing a key would be one write to the server")
        assertNotNull(first)
    }

    @Test
    fun shouldSendTheSameKeyOnEveryAttemptOfAnUpdateAndADelete() = runTest {
        val client = TicketClient(failure = offline)
        val repository = TicketOfflineRepository(client)
        repository.update(ticket("edit"), "existing-1")
        repository.delete("existing-2")

        repository.sync()
        client.failure = null
        repository.sync()

        assertEquals(1, keysOf(client, "update:existing-1").toSet().size)
        assertEquals(2, keysOf(client, "update:existing-1").size)
        assertEquals(1, keysOf(client, "delete:existing-2").toSet().size)
        assertNotNull(keysOf(client, "delete:existing-2").first())
    }

    @Test
    fun shouldSendTheKeyOnALinkAndAnUnlink() = runTest {
        val client = TicketClient()
        val repository = TicketOfflineRepository(client)
        repository.linkLabels("owner", "label-1")
        repository.unlinkLabels("owner", "label-2")

        repository.sync()

        assertNotNull(keysOf(client, "link:owner").single())
        assertNotNull(keysOf(client, "unlink:owner").single())
        assertNotEquals(keysOf(client, "link:owner"), keysOf(client, "unlink:owner"))
    }

    // The invariant of the whole feature: whatever the order of events, a key is only ever sent with one body.
    private fun assertNoKeyNamesTwoBodies(client: TicketClient) {
        val bodiesByKey = client.sentBodies.groupBy({ it.second }, { it.third })
        bodiesByKey.forEach { (key, bodies) ->
            assertEquals(1, bodies.toSet().size, "the key $key named ${bodies.toSet().size} bodies")
        }
    }

    @Test
    fun shouldNotMergeAnEditIntoACreateThatWasAlreadySentAndSendTheEditUnderAKeyOfItsOwn() = runTest {
        val client = TicketClient(failure = offline)
        val repository = TicketOfflineRepository(client)
        val id = repository.save(ticket("a"))
        repository.sync()

        repository.update(ticket("b"), id)
        client.failure = null
        repository.sync()

        assertEquals(1, keysOf(client, "save").toSet().size, "the create that may have landed keeps its key")
        assertEquals(2, keysOf(client, "save").size, "and is sent again with it")
        assertEquals(setOf(ticket("a")), client.sentBodies.filter { it.first == "save" }.map { it.third }.toSet())
        val editKey = keysOf(client, "update:server-1").single()
        assertNotNull(editKey)
        assertNotEquals(keysOf(client, "save").first(), editKey, "the edit is a write of its own")
        assertNoKeyNamesTwoBodies(client)
    }

    @Test
    fun shouldKeepTheSentCreatesKeyEvenWhenTheEditHasTheSameBody() = runTest {
        val client = TicketClient(failure = offline)
        val repository = TicketOfflineRepository(client)
        val id = repository.save(ticket("a"))
        repository.sync()

        repository.update(ticket("a"), id)
        repository.sync()

        assertEquals(1, keysOf(client, "save").toSet().size)
        assertNoKeyNamesTwoBodies(client)
    }

    @Test
    fun shouldMergeAnEditIntoACreateThatWasNeverSentAndSendItUnderOneKeyForTheNewBody() = runTest {
        val client = TicketClient(failure = offline)
        val repository = TicketOfflineRepository(client)
        val id = repository.save(ticket("a"))
        repository.update(ticket("b"), id)

        repository.sync()
        repository.sync()

        assertEquals(listOf(ticket("b")), client.sentBodies.filter { it.first == "save" }.map { it.third }.distinct())
        assertEquals(1, keysOf(client, "save").toSet().size)
        assertEquals(emptyList(), keysOf(client, "update:$id"), "there is no update: the create carries the edit")
        assertNoKeyNamesTwoBodies(client)
    }

    @Test
    fun shouldSendTheSameKeyForTheSameRunOfCreatesAndAnotherWhenTheRunChanges() = runTest {
        val client = TicketClient(failure = offline)
        val repository = TicketOfflineRepository(client)
        repository.save(ticket("a"))
        repository.save(ticket("b"))
        repository.sync()
        repository.sync()
        repository.save(ticket("c"))

        repository.sync()

        val keys = keysOf(client, "saveAll")
        assertEquals(3, keys.size)
        assertNotNull(keys[0])
        assertEquals(keys[0], keys[1], "the same run is the same request")
        assertNotEquals(keys[1], keys[2], "a longer run is another request, and one key must not name two bodies")
    }

    @Test
    fun shouldSendTheSameKeyOnEveryAttemptOfAQueueOnlyBatch() = runTest {
        val client = PlayEventClient(failure = offline)
        val repository = PlayEventOfflineRepository(client)
        repeat(3) { repository.save(PlayEventRequest(track = "t$it", playedAt = 1L)) }

        repository.sync()
        repository.sync()

        val keys = client.sentKeys.map { it.second }
        assertEquals(2, keys.size)
        assertNotNull(keys[0])
        assertEquals(keys[0], keys[1])
    }

    @Test
    fun shouldDropAWriteTheServerSaysReusedItsKeyAndReportIt() = runTest {
        val client =
            TicketClient(
                failure =
                    KmpClientException(
                        "reused",
                        KmpFailure(KmpFailureKind.INVALID),
                        status = 422,
                        problem = KmpProblem(status = 422, code = IDEMPOTENCY_KEY_REUSED_CODE),
                    )
            )
        val repository = TicketOfflineRepository(client)
        repository.update(ticket("edit"), "existing-1")

        repository.sync()
        repository.sync()

        assertEquals(1, keysOf(client, "update:existing-1").size, "it is never sent again")
        assertEquals(0, repository.observePendingCount().first(), "the write left the queue")
        assertEquals(SyncRejectionReason.KEY_REUSED, repository.rejections.value.single().reason)
        assertEquals(emptyList(), repository.conflicts.value, "a reused key is not a version conflict")
    }
}
