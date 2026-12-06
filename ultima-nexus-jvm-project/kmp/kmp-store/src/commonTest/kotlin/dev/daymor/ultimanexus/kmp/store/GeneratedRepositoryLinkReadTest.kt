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
import dev.daymor.ultimanexus.kmp.store.generated.TicketResponse
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest

/**
 * Relationship links readable without a connection, driven through a real generated repository: pulled with the rows,
 * changed at once by a queued link or unlink, and reconciled with the server's answer on sync.
 */
class GeneratedRepositoryLinkReadTest {

    private val noRoute = KmpClientException("no route", KmpFailure(KmpFailureKind.OFFLINE, "no route"))

    private fun client() =
        TicketClient(listed = listOf(TicketResponse(id = "1", title = "one"), TicketResponse(id = "2", title = "two")))
            .also { it.labelsOf["1"] = listOf("a", "b") }

    @Test
    fun shouldReadTheLinksTheServerReportedAfterThePull() = runTest {
        val repository = TicketOfflineRepository(client())

        repository.sync()

        assertEquals(mapOf("1" to setOf("a", "b")), repository.allLinkedLabels())
        assertEquals(setOf("a", "b"), repository.linkedLabels("1"))
        assertEquals(emptySet(), repository.linkedLabels("2"))
    }

    @Test
    fun shouldStillReadTheLinksWhenTheDeviceIsOffline() = runTest {
        val client = client()
        val repository = TicketOfflineRepository(client)
        repository.sync()
        client.failure = noRoute

        repository.sync()

        assertEquals(setOf("a", "b"), repository.observeLinkedLabels("1").first())
    }

    @Test
    fun shouldFindTheRowsLinkedToATarget() = runTest {
        val repository = TicketOfflineRepository(client())
        repository.sync()

        assertEquals(listOf("1"), repository.findRowsLinkedToLabels("a").map { it.id })
        assertEquals(listOf("1"), repository.observeRowsLinkedToLabels("b").first().map { it.id })
        assertEquals(emptyList(), repository.findRowsLinkedToLabels("zzz"))
    }

    @Test
    fun shouldShowAQueuedLinkAndUnlinkAtOnce() = runTest {
        val client = client()
        val repository = TicketOfflineRepository(client)
        repository.sync()
        client.failure = noRoute

        repository.linkLabels("2", "c")
        repository.unlinkLabels("1", "a")

        assertEquals(mapOf("1" to setOf("b"), "2" to setOf("c")), repository.allLinkedLabels())
        assertEquals(listOf("2"), repository.findRowsLinkedToLabels("c").map { it.id })
    }

    @Test
    fun shouldReconcileASentLinkWithTheServersAnswerOnSync() = runTest {
        val client = client()
        val repository = TicketOfflineRepository(client)
        repository.sync()

        repository.linkLabels("2", "c")
        client.labelsOf["2"] = listOf("c")
        repository.sync()

        assertEquals(listOf("2" to "c"), client.linked)
        assertEquals(setOf("c"), repository.linkedLabels("2"))
    }

    @Test
    fun shouldDropALinkSomeoneElseRemovedWhenThePullReplacesThem() = runTest {
        val client = client()
        val repository = TicketOfflineRepository(client)
        repository.sync()
        client.labelsOf["1"] = listOf("b")

        repository.sync()

        assertEquals(setOf("b"), repository.linkedLabels("1"))
    }

    @Test
    fun shouldTakeTheLinksFromABulkReadWhenOneWasGiven() = runTest {
        val client = client()
        val asked = mutableListOf<List<String>>()
        val repository =
            TicketOfflineRepository(
                client,
                linkPull = { relation, owners ->
                    asked.add(owners)
                    mapOf("2" to setOf(relation))
                },
            )

        repository.sync()

        assertEquals(mapOf("2" to setOf("labels")), repository.allLinkedLabels())
        assertEquals(listOf(listOf("1", "2")), asked)
        assertEquals(0, client.labelReads, "a bulk read replaces the request per row")
    }

    @Test
    fun shouldForgetTheLinksWithTheRestOfTheLocalData() = runTest {
        val repository = TicketOfflineRepository(client())
        repository.sync()

        repository.forgetLocalData()

        assertEquals(emptyMap(), repository.allLinkedLabels())
    }

    @Test
    fun shouldFollowPagedLinkReadsToTheEnd() = runTest {
        val client = client()
        val repository = TicketOfflineRepository(client)
        client.pageCap = 1
        repository.sync()

        assertEquals(setOf("a", "b"), repository.linkedLabels("1"), "paged reads are followed to the end")
    }
}
