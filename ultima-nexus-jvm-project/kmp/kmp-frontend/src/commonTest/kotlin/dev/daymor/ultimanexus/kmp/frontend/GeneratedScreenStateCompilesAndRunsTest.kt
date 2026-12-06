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

package dev.daymor.ultimanexus.kmp.frontend

import dev.daymor.ultimanexus.kmp.client.KmpClientException
import dev.daymor.ultimanexus.kmp.client.userMessage
import dev.daymor.ultimanexus.kmp.frontend.generated.TicketClient
import dev.daymor.ultimanexus.kmp.frontend.generated.TicketRequest
import dev.daymor.ultimanexus.kmp.frontend.generated.TicketResponse
import dev.daymor.ultimanexus.kmp.frontend.generated.TicketScreenState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest

/**
 * Exercises a checked-in copy of real generator output.
 *
 * A test that asserts the generated *text* cannot tell whether the code type-checks, let alone whether it behaves.
 * These tests run the generated state holder against a stand-in client, so a generator change that still renders
 * plausible Kotlin but breaks the behaviour fails here.
 */
class GeneratedScreenStateCompilesAndRunsTest {

    private val roofLeak = TicketResponse(id = "1", title = "Roof leak")

    @Test
    fun loadsThroughTheClientAndSettles() = runTest {
        val client = TicketClient(listed = listOf(roofLeak))
        val state = TicketScreenState(client, TestScope(testScheduler))

        state.refresh()
        testScheduler.advanceUntilIdle()

        assertEquals(1, client.loads)
        assertEquals(listOf(roofLeak), state.state.value.items)
        assertEquals(LoadState.Idle, state.state.value.load)
    }

    @Test
    fun reportsAFailedLoadRatherThanThrowing() = runTest {
        val client = TicketClient(failure = KmpClientException("service unavailable"))
        val state = TicketScreenState(client, TestScope(testScheduler))

        state.refresh()
        testScheduler.advanceUntilIdle()

        val load = state.state.value.load
        assertTrue(load is LoadState.Failed, "a failed load surfaces as state, not as a thrown exception")
        assertFalse(load.message().contains("service unavailable"), "the transport's own words must not reach a screen")
        assertEquals(load.failure.userMessage(), load.message())
    }

    @Test
    fun selectsOneRecordForTheDetailScreen() = runTest {
        val client = TicketClient(listed = listOf(roofLeak))
        val state = TicketScreenState(client, TestScope(testScheduler))

        state.select("1")
        testScheduler.advanceUntilIdle()

        assertEquals(roofLeak, state.state.value.selected)
    }

    @Test
    fun clearsTheSelectionOnTheWayBack() = runTest {
        val client = TicketClient(listed = listOf(roofLeak))
        val state = TicketScreenState(client, TestScope(testScheduler))

        state.select("1")
        testScheduler.advanceUntilIdle()
        state.clearSelection()

        assertNull(state.state.value.selected, "leaving detail must not leave the record on screen")
    }

    @Test
    fun editsTheFormWithoutTouchingTheClient() = runTest {
        val client = TicketClient()
        val state = TicketScreenState(client, TestScope(testScheduler))

        state.editTitle("Broken lift")
        testScheduler.advanceUntilIdle()

        assertEquals("Broken lift", state.state.value.form.title)
        assertEquals(0, client.loads)
    }

    @Test
    fun submitsThenClearsTheFormAndReloads() = runTest {
        val client = TicketClient()
        val state = TicketScreenState(client, TestScope(testScheduler))

        state.editTitle("Broken lift")
        state.submit()
        testScheduler.advanceUntilIdle()

        assertEquals(listOf(TicketRequest(title = "Broken lift")), client.saved)
        assertEquals("", state.state.value.form.title)
        assertEquals(1, client.loads, "a successful submit refreshes the list it just changed")
    }

    @Test
    fun refusesToSubmitAnInvalidFormAndSaysWhy() = runTest {
        val client = TicketClient()
        val state = TicketScreenState(client, TestScope(testScheduler))

        state.submit()
        testScheduler.advanceUntilIdle()

        assertTrue(client.saved.isEmpty(), "an invalid form must never reach the client")
        assertTrue(state.state.value.form.submitted, "submitting reveals the errors that were being held back")
        assertEquals(FieldError.REQUIRED, state.state.value.form.errors["title"])
    }

    @Test
    fun holdsBackErrorsUntilTheFormIsSubmitted() = runTest {
        val client = TicketClient()
        val state = TicketScreenState(client, TestScope(testScheduler))

        assertTrue(
            state.state.value.form.errors.isEmpty(),
            "an untouched form must not accuse the user of leaving fields blank",
        )
    }

    @Test
    fun seedsTheFormFromTheRecordBeingEdited() = runTest {
        val client = TicketClient(listed = listOf(TicketResponse(id = "1", title = "Roof leak", priority = 3)))
        val state = TicketScreenState(client, TestScope(testScheduler))

        state.edit("1")
        testScheduler.advanceUntilIdle()

        assertEquals("Roof leak", state.state.value.form.title)
        assertEquals("3", state.state.value.form.priority, "a stored number edits as its text, not as 'null'")
        assertEquals("1", state.state.value.editing)
    }

    @Test
    fun submitsAnEditAsAReplacementNotAsACreate() = runTest {
        val client = TicketClient(listed = listOf(roofLeak))
        val state = TicketScreenState(client, TestScope(testScheduler))
        state.edit("1")
        testScheduler.advanceUntilIdle()

        state.editTitle("Roof fixed")
        state.submit()
        testScheduler.advanceUntilIdle()

        assertEquals(listOf("1" to TicketRequest(title = "Roof fixed")), client.updated)
        assertTrue(client.saved.isEmpty(), "editing an existing record must never create a duplicate")
        assertNull(state.state.value.editing, "the next submit is a create again")
    }

    @Test
    fun submitsANewRecordAsACreateWhenNothingIsBeingEdited() = runTest {
        val client = TicketClient()
        val state = TicketScreenState(client, TestScope(testScheduler))

        state.editTitle("Broken lift")
        state.submit()
        testScheduler.advanceUntilIdle()

        assertEquals(listOf(TicketRequest(title = "Broken lift")), client.saved)
        assertTrue(client.updated.isEmpty())
    }

    @Test
    fun runsTheDoneCallbackOnlyAfterASuccessfulSave() = runTest {
        val client = TicketClient()
        val state = TicketScreenState(client, TestScope(testScheduler))
        var done = false

        state.editTitle("Broken lift")
        state.submit { done = true }
        testScheduler.advanceUntilIdle()

        assertTrue(done, "a successful save hands control back so the screen can navigate")
    }

    @Test
    fun handsTheCreatedRowToTheCallbackSoTheCallerCanUseIt() = runTest {
        val client = TicketClient()
        val state = TicketScreenState(client, TestScope(testScheduler))
        var created: TicketResponse? = null

        state.editTitle("Broken lift")
        state.submit { created = it }
        testScheduler.advanceUntilIdle()

        assertEquals(TicketResponse(id = TicketClient.STORED_ID, title = "Broken lift", urgent = false), created)
    }

    @Test
    fun handsTheReplacedRowToTheCallbackAfterAnEdit() = runTest {
        val client = TicketClient(listed = listOf(roofLeak))
        val state = TicketScreenState(client, TestScope(testScheduler))
        var replaced: TicketResponse? = null
        state.edit("1")
        testScheduler.advanceUntilIdle()

        state.editTitle("Roof fixed")
        state.submit { replaced = it }
        testScheduler.advanceUntilIdle()

        assertEquals("1", replaced?.id)
        assertEquals("Roof fixed", replaced?.title)
    }

    @Test
    fun stillReportsSuccessWhenTheServerAnswersWithoutABody() = runTest {
        val client = TicketClient(answersWithBody = false)
        val state = TicketScreenState(client, TestScope(testScheduler))
        var done = false
        var row: TicketResponse? = roofLeak

        state.editTitle("Broken lift")
        state.submit {
            done = true
            row = it
        }
        testScheduler.advanceUntilIdle()

        assertTrue(done, "a write the server accepted is a success even when it returned no row")
        assertNull(row)
    }

    @Test
    fun refusesASecondSubmitWhileTheFirstIsInFlight() = runTest {
        val client = TicketClient()
        val state = TicketScreenState(client, TestScope(testScheduler))

        state.editTitle("Broken lift")
        state.submit()
        val savingDuringTheWrite = state.state.value.saving
        state.submit()
        testScheduler.advanceUntilIdle()

        assertTrue(savingDuringTheWrite, "the screen is told a save is in flight")
        assertEquals(1, client.saved.size, "a double tap must not create the record twice")
        assertFalse(state.state.value.saving, "a settled save lets the next one through")
    }

    @Test
    fun letsTheNextSubmitThroughAfterAFailedSave() = runTest {
        val client = TicketClient(failure = KmpClientException("rejected"))
        val state = TicketScreenState(client, TestScope(testScheduler))

        state.editTitle("Broken lift")
        state.submit()
        testScheduler.advanceUntilIdle()

        assertFalse(state.state.value.saving, "a refusal must not leave the save button disabled for good")
    }

    @Test
    fun doesNotRunTheDoneCallbackForAnInvalidForm() = runTest {
        val client = TicketClient()
        val state = TicketScreenState(client, TestScope(testScheduler))
        var done = false

        state.submit { done = true }
        testScheduler.advanceUntilIdle()

        assertTrue(!done, "navigating away from an invalid form would silently drop the user's input")
        assertTrue(client.saved.isEmpty())
    }

    @Test
    fun doesNotRunTheDoneCallbackWhenTheSaveFailed() = runTest {
        val client = TicketClient(failure = KmpClientException("rejected"))
        val state = TicketScreenState(client, TestScope(testScheduler))
        var done = false

        state.editTitle("Broken lift")
        state.submit { done = true }
        testScheduler.advanceUntilIdle()

        assertTrue(!done, "the failure must stay on screen instead of navigating away from it")
        assertTrue(state.state.value.load is LoadState.Failed)
    }

    @Test
    fun deletesThroughTheClientAndReloads() = runTest {
        val client = TicketClient(listed = listOf(roofLeak))
        val state = TicketScreenState(client, TestScope(testScheduler))

        state.delete("1")
        testScheduler.advanceUntilIdle()

        assertEquals(listOf("1"), client.deleted)
        assertNull(state.state.value.selected)
    }

    @Test
    fun keepsAKeystrokeThatLandedWhileARefreshWasInFlight() = runTest {
        val client = TicketClient(listed = listOf(roofLeak))
        val state = TicketScreenState(client, TestScope(testScheduler))

        state.refresh()
        state.editTitle("typed mid-load")
        testScheduler.advanceUntilIdle()

        assertEquals(
            "typed mid-load",
            state.state.value.form.title,
            "a refresh applying a whole stale snapshot would silently discard the keystroke",
        )
        assertEquals(listOf(roofLeak), state.state.value.items, "the refresh result still lands")
    }
}
