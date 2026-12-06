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
import dev.daymor.ultimanexus.kmp.store.generated.TicketClient
import dev.daymor.ultimanexus.kmp.store.generated.TicketOfflineRepository
import dev.daymor.ultimanexus.kmp.store.generated.TicketRequest
import dev.daymor.ultimanexus.kmp.store.generated.TicketResponse
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest

/**
 * Behaviour of a real generated offline repository, compiled and executed.
 *
 * The file under `generated/` is verbatim output of the annotation processor for an entity that asked for an offline
 * multiplatform frontend. Asserting the generator's rendered text cannot show that the text works — a form whose submit
 * guard was vacuous type-checked and read correctly, and only running it revealed the defect. These tests run it.
 */
class GeneratedRepositoryCompilesAndRunsTest {

    private fun repository(client: TicketClient) = TicketOfflineRepository(client)

    private fun progressive(
        client: TicketClient,
        store: EntityStore<TicketResponse> = InMemoryEntityStore { it.id.orEmpty() },
    ) = TicketOfflineRepository(client, store = store, progressive = true)

    @Test
    fun shouldAcceptAWriteWithNoConnectionSoTheUserIsNeverBlocked() = runTest {
        val client = TicketClient(failure = KmpClientException("offline"))
        val repository = repository(client)

        repository.save(TicketRequest(title = "written offline"), "local-1")

        assertEquals(1, repository.observePendingCount().first(), "the change must be recorded, not refused")
    }

    @Test
    fun shouldReportPendingRatherThanThrowWhenTheServerCannotBeReached() = runTest {
        val client = TicketClient(failure = KmpClientException("offline"))
        val repository = repository(client)
        repository.save(TicketRequest(title = "queued"), "local-1")

        val state = repository.sync()

        assertTrue(state is SyncState.Failed, "a screen has nowhere to catch an exception; was $state")
        assertEquals(1, repository.observePendingCount().first(), "the change is still owed")
    }

    @Test
    fun shouldSendTheQueuedChangeOnceTheServerIsReachableAgain() = runTest {
        val client = TicketClient(failure = KmpClientException("offline"))
        val repository = repository(client)
        repository.save(TicketRequest(title = "queued"), "local-1")
        repository.sync()

        client.failure = null
        val state = repository.sync()

        assertEquals(listOf(TicketRequest(title = "queued")), client.saved)
        assertEquals(0, repository.observePendingCount().first())
        assertEquals(SyncState.Synced, state)
    }

    @Test
    fun shouldRoundTripTheQueuedBodyThroughItsEncodedForm() = runTest {
        val client = TicketClient()
        val repository = repository(client)

        repository.save(TicketRequest(title = "kept", priority = 7, urgent = true), "local-1")
        repository.sync()

        assertEquals(
            listOf(TicketRequest(title = "kept", priority = 7, urgent = true)),
            client.saved,
            "the queue stores encoded text, so every field has to survive the encode and decode",
        )
    }

    @Test
    fun shouldHoldWhatTheServerReturnedAfterASync() = runTest {
        val client = TicketClient(listed = listOf(TicketResponse(id = "1", title = "from server")))
        val repository = repository(client)

        repository.sync()

        assertEquals(listOf(TicketResponse(id = "1", title = "from server")), repository.findAll())
    }

    @Test
    fun shouldHideADeletedRowImmediatelyBecauseItNeedsNothingFromTheServer() = runTest {
        val client =
            TicketClient(listed = listOf(TicketResponse(id = "1", title = "a"), TicketResponse(id = "2", title = "b")))
        val repository = repository(client)
        repository.sync()

        repository.delete("1")

        assertEquals(
            listOf("2"),
            repository.findAll().map { it.id },
            "the row was already there, so hiding it is what the user asked for",
        )
    }

    @Test
    fun shouldPushTheDeleteToTheServerOnTheNextSync() = runTest {
        val client = TicketClient(listed = listOf(TicketResponse(id = "1", title = "a")))
        val repository = repository(client)
        repository.sync()
        repository.delete("1")

        client.listed = emptyList()
        repository.sync()

        assertEquals(listOf("1"), client.deleted)
    }

    @Test
    fun shouldReachAnAlreadyComposedScreenWhenASyncPulledNewerRows() = runTest {
        val client = TicketClient(listed = listOf(TicketResponse(id = "1", title = "first")))
        val repository = repository(client)
        repository.sync()

        client.listed = listOf(TicketResponse(id = "1", title = "second"))
        repository.sync()

        assertEquals(
            "second",
            repository.observeAll().first().single().title,
            "a snapshot read would leave a composed screen showing what was true when it asked",
        )
    }

    @Test
    fun shouldDropARowTheServerNoLongerReturns() = runTest {
        val client =
            TicketClient(listed = listOf(TicketResponse(id = "1", title = "a"), TicketResponse(id = "2", title = "b")))
        val repository = repository(client)
        repository.sync()

        client.listed = listOf(TicketResponse(id = "1", title = "a"))
        repository.sync()

        assertEquals(
            listOf("1"),
            repository.findAll().map { it.id },
            "a row someone else deleted must not stay on screen forever",
        )
    }

    @Test
    fun shouldKeepServingReadsFromTheStoreWhileTheServerIsUnreachable() = runTest {
        val client = TicketClient(listed = listOf(TicketResponse(id = "1", title = "cached")))
        val repository = repository(client)
        repository.sync()

        client.failure = KmpClientException("offline")
        repository.sync()

        assertEquals(
            listOf(TicketResponse(id = "1", title = "cached")),
            repository.findAll(),
            "a failed pull must not empty a screen that was showing data",
        )
    }

    @Test
    fun shouldFindOneRowByIdentityFromTheStore() = runTest {
        val client = TicketClient(listed = listOf(TicketResponse(id = "1", title = "a")))
        val repository = repository(client)
        repository.sync()

        assertEquals("a", repository.findById("1")?.title)
    }

    @Test
    fun shouldDropTheStoredRowsWhenForgettingLocalData() = runTest {
        val client = TicketClient(listed = listOf(TicketResponse(id = "1", title = "theirs")))
        val repository = repository(client)
        repository.sync()

        repository.forgetLocalData()

        assertEquals(emptyList(), repository.findAll(), "signing out must not leave their rows behind")
    }

    @Test
    fun shouldDropTheQueuedChangesWhenForgettingLocalData() = runTest {
        val client = TicketClient(failure = KmpClientException("offline"))
        val repository = repository(client)
        repository.save(TicketRequest(title = "theirs, unsent"), "local-1")

        repository.forgetLocalData()

        assertEquals(
            0,
            repository.observePendingCount().first(),
            "an unsent edit left queued would be pushed under whoever signs in next",
        )
    }

    @Test
    fun shouldNotPushAForgottenChangeOnALaterSync() = runTest {
        val client = TicketClient(failure = KmpClientException("offline"))
        val repository = repository(client)
        repository.save(TicketRequest(title = "theirs, unsent"), "local-1")
        repository.forgetLocalData()

        client.failure = null
        repository.sync()

        assertEquals(emptyList(), client.saved, "forgetting has to survive the next connection")
    }

    @Test
    fun shouldQueueAnUpdateAndPushItToTheServerAsAReplacement() = runTest {
        val client = TicketClient(listed = listOf(TicketResponse(id = "1", title = "before")))
        val repository = repository(client)
        repository.sync()

        repository.update(TicketRequest(title = "after"), "1")
        repository.sync()

        assertEquals(
            listOf("1" to TicketRequest(title = "after")),
            client.updated,
            "an edit must replace the record on the server, not create a duplicate of it",
        )
        assertEquals(emptyList(), client.saved, "an edit must never travel as a create")
    }

    @Test
    fun shouldKeepAnUpdateQueuedWhileTheServerCannotBeReached() = runTest {
        val client = TicketClient(listed = listOf(TicketResponse(id = "1", title = "before")))
        val repository = repository(client)
        repository.sync()

        client.failure = KmpClientException("offline")
        repository.update(TicketRequest(title = "after"), "1")
        repository.sync()

        client.failure = null
        repository.sync()

        assertEquals(listOf("1" to TicketRequest(title = "after")), client.updated)
    }

    @Test
    fun shouldPushOnlyTheDeleteWhenARowWasEditedAndThenDeleted() = runTest {
        val client = TicketClient(listed = listOf(TicketResponse(id = "1", title = "a")))
        val repository = repository(client)
        repository.sync()

        client.failure = KmpClientException("offline")
        repository.update(TicketRequest(title = "edited"), "1")
        repository.delete("1")
        client.failure = null
        client.listed = emptyList()
        repository.sync()

        assertEquals(emptyList(), client.updated, "the delete supersedes the edit for the same row")
        assertEquals(listOf("1"), client.deleted)
    }

    @Test
    fun shouldDropARowTheServerReturnedWithNoIdentity() = runTest {
        val client =
            TicketClient(
                listed = listOf(TicketResponse(id = null, title = "broken"), TicketResponse(id = "1", title = "kept"))
            )
        val repository = repository(client)

        repository.sync()

        assertEquals(
            listOf("1"),
            repository.findAll().map { it.id },
            "an id-less row has no key and would silently overwrite every other id-less row",
        )
    }

    private fun tickets(count: Int) = List(count) { TicketResponse(id = "t$it", title = "ticket $it") }

    @Test
    fun shouldStoreEveryRowOfAListLongerThanOnePage() = runTest {
        val client = TicketClient(listed = tickets(1_250), pageCap = 500)
        val repository = repository(client)

        val state = repository.sync()

        assertEquals(SyncState.Synced, state)
        assertEquals(1_250, repository.findAll().size, "rows past the first page were silently dropped")
        assertEquals(listOf(1, 2, 3, 4), client.requestedPages, "the last full page is followed by one empty page")
    }

    @Test
    fun shouldStoreEveryRowWhenThePageHoldsFewerRowsThanAsked() = runTest {
        val client = TicketClient(listed = tickets(38), pageCap = 20)
        val repository = repository(client)

        repository.sync()

        assertEquals(38, repository.findAll().size, "a server capping the size makes every page look short")
    }

    @Test
    fun shouldKeepThePreviousRowsWhenALaterPageFails() = runTest {
        val client = TicketClient(listed = tickets(3), pageCap = 2)
        val repository = repository(client)
        repository.sync()
        client.listed = tickets(10)
        client.failFromPage = 2

        val state = repository.sync()

        assertTrue(state is SyncState.Failed, "a pull cut short must be reported; was $state")
        assertEquals(tickets(3), repository.findAll(), "a partial list must never replace the stored rows")
    }

    @Test
    fun shouldStopWhenTheServerIgnoresPaging() = runTest {
        val client = TicketClient(listed = tickets(5), ignorePaging = true)
        val repository = repository(client)

        val state = repository.sync()

        assertEquals(SyncState.Synced, state)
        assertEquals(5, repository.findAll().size, "a repeated answer must not be stored twice")
        assertEquals(listOf(1, 2), client.requestedPages)
    }

    @Test
    fun shouldMintAnIdentityThatDoesNotCollideWithoutCoordinating() {

        // 10 000 draws instead of a handful: by the birthday bound a weak generator collides
        // here, where 64 draws would pass on nearly anything — including a plain counter.
        val identities = List(10_000) { newLocalId() }

        assertEquals(identities.size, identities.toSet().size, "two devices offline must not collide")
    }

    @Test
    fun shouldMintARandomUuidRatherThanSomethingMerelyDistinct() {

        val shape = Regex("[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}")

        repeat(100) {
            val id = newLocalId()

            assertTrue(shape.matches(id), "a version-4 UUID carries its randomness guarantee in its shape; was '$id'")
        }
    }

    @Test
    fun shouldStoreEveryRowOfAListLongerThanOnePageWhenPullingProgressively() = runTest {
        val client = TicketClient(listed = tickets(1_250), pageCap = 500)
        val repository = progressive(client)

        val state = repository.sync()

        assertEquals(SyncState.Synced, state)
        assertEquals(1_250, repository.findAll().size)
        assertEquals(listOf(1, 2, 3, 4), client.requestedPages)
        assertEquals(SyncProgress(loaded = 1_250, running = false), repository.progress.value)
    }

    @Test
    fun shouldHoldTheFirstPageWhileTheSecondIsStillBeingRequested() = runTest {
        val store = InMemoryEntityStore<TicketResponse> { it.id.orEmpty() }
        val client = TicketClient(listed = tickets(1_100), pageCap = 500)
        val stored = mutableListOf<Int>()
        client.onRequest = { stored.add(store.findAll().size) }
        val repository = progressive(client, store)

        repository.sync()

        assertEquals(listOf(0, 500, 1_000, 1_100), stored, "a page was not stored before the next was requested")
    }

    @Test
    fun shouldRemoveARowTheServerNoLongerReturnsOnlyOnceTheProgressivePullIsComplete() = runTest {
        val client = TicketClient(listed = tickets(3), pageCap = 2)
        val repository = progressive(client)
        repository.sync()
        client.listed = tickets(2)

        val state = repository.sync()

        assertEquals(SyncState.Synced, state)
        assertEquals(tickets(2), repository.findAll())
    }

    @Test
    fun shouldKeepPreviousAndPulledRowsWhenALaterProgressivePageFails() = runTest {
        val client = TicketClient(listed = tickets(3), pageCap = 2)
        val repository = progressive(client)
        repository.sync()
        client.listed = listOf(TicketResponse(id = "t0", title = "renamed")) + tickets(3).drop(1)
        client.failFromPage = 2

        val state = repository.sync()

        assertTrue(state is SyncState.Failed, "a pull cut short must be reported; was $state")
        assertEquals(
            setOf("t0", "t1", "t2"),
            repository.findAll().map { it.id }.toSet(),
            "a row the server may still hold must not be pruned and none may be lost",
        )
        assertEquals("renamed", repository.findById("t0")?.title, "the page that arrived must be kept")
    }

    @Test
    fun shouldStopWhenTheServerIgnoresPagingWhilePullingProgressively() = runTest {
        val client = TicketClient(listed = tickets(5), ignorePaging = true)
        val repository = progressive(client)

        val state = repository.sync()

        assertEquals(SyncState.Synced, state)
        assertEquals(5, repository.findAll().size)
        assertEquals(listOf(1, 2), client.requestedPages)
    }

    @Test
    fun shouldDropARowWithNoIdentityWhenPullingProgressively() = runTest {
        val client =
            TicketClient(listed = listOf(TicketResponse(id = null, title = "x"), TicketResponse(id = "1", title = "y")))
        val repository = progressive(client)

        repository.sync()

        assertEquals(listOf("1"), repository.findAll().map { it.id })
    }

    @Test
    fun shouldStayIdleWhenNotPulledProgressively() = runTest {
        val repository = repository(TicketClient(listed = tickets(3)))

        repository.sync()

        assertEquals(SyncProgress.Idle, repository.progress.value)
    }
}
