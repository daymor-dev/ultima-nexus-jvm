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

import dev.daymor.ultimanexus.kmp.client.KmpChildRow
import dev.daymor.ultimanexus.kmp.client.KmpClientException
import dev.daymor.ultimanexus.kmp.frontend.shelf.ShelfClient
import dev.daymor.ultimanexus.kmp.frontend.shelf.ShelfScreenState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest

/**
 * Exercises a checked-in copy of the real generator output for a parent with an ordered-children editor.
 *
 * The form is Compose and cannot be composed here, but everything the editor drives lives in the generated state
 * holder, so this runs that holder against a stand-in client: a generator change that still renders plausible Kotlin
 * but breaks reading, shaping or storing the list fails here instead of in a consumer's build.
 */
class GeneratedChildrenEditorStateCompilesAndRunsTest {

    private fun client(vararg titles: String, failure: KmpClientException? = null): ShelfClient =
        ShelfClient(failure).also { client ->
            titles.forEachIndexed { place, title ->
                client.books.add(KmpChildRow("id-$place", mapOf("title" to title)))
            }
        }

    private fun ShelfScreenState.titles(): List<String> =
        state.value.booksEditor.rows.map { it.values.getValue("title") }

    @Test
    fun readsTheEditorOfTheParentItIsAskedFor() = runTest {
        val client = client("Dune", "Emma")
        val state = ShelfScreenState(client, TestScope(testScheduler))

        state.loadBooksEditor("shelf-1")
        testScheduler.advanceUntilIdle()

        assertEquals(listOf("shelf-1"), client.read)
        assertEquals(listOf("Dune", "Emma"), state.titles())
        assertEquals("Books", state.state.value.booksEditor.label)
        assertEquals(LoadState.Idle, state.state.value.booksEditor.load)
    }

    @Test
    fun changesTheListOnTheDeviceAndSendsNothingUntilSaved() = runTest {
        val client = client("Dune", "Emma")
        val state = ShelfScreenState(client, TestScope(testScheduler))
        state.loadBooksEditor("shelf-1")
        testScheduler.advanceUntilIdle()

        state.addBooksRow()
        state.editBooksCell(2, "title", "Persuasion")
        state.moveBooksRow(2, -1)
        state.removeBooksRow(0)
        testScheduler.advanceUntilIdle()

        assertEquals(listOf("Persuasion", "Emma"), state.titles())
        assertTrue(client.replaced.isEmpty(), "nothing reaches the server before the list is saved")
        assertEquals(2, client.books.size)
    }

    @Test
    fun storesTheWholeListInOrderAndShowsWhatTheServerKept() = runTest {
        val client = client("Dune", "Emma")
        val state = ShelfScreenState(client, TestScope(testScheduler))
        state.loadBooksEditor("shelf-1")
        testScheduler.advanceUntilIdle()

        state.addBooksRow()
        state.editBooksCell(2, "title", "Persuasion")
        state.moveBooksRow(2, -1)
        state.saveBooksEditor("shelf-1")
        testScheduler.advanceUntilIdle()

        assertEquals(1, client.replaced.size, "the whole list goes in one call")
        assertEquals(listOf("id-0", null, "id-1"), client.replaced.single().map { it.id })
        assertEquals(listOf("Dune", "Persuasion", "Emma"), client.replaced.single().map { it.values.getValue("title") })
        val shown = state.state.value.booksEditor
        assertEquals(listOf("id-0", "new-1", "id-1"), shown.rows.map { it.id }, "the new row shows the id it was given")
        assertTrue(shown.saved)
        assertFalse(shown.saving)
    }

    @Test
    fun refusesASecondSaveWhileOneIsInFlight() = runTest {
        val client = client("Dune")
        val state = ShelfScreenState(client, TestScope(testScheduler))
        state.loadBooksEditor("shelf-1")
        testScheduler.advanceUntilIdle()

        state.saveBooksEditor("shelf-1")
        state.saveBooksEditor("shelf-1")
        testScheduler.advanceUntilIdle()

        assertEquals(1, client.replaced.size, "a double tap must not send the list twice")
    }

    @Test
    fun savesNothingBeforeTheEditorWasRead() = runTest {
        val client = client("Dune")
        val state = ShelfScreenState(client, TestScope(testScheduler))

        state.saveBooksEditor("shelf-1")
        testScheduler.advanceUntilIdle()

        assertTrue(client.replaced.isEmpty(), "an unread editor holds nothing to store, and would erase the list")
    }

    @Test
    fun reportsAFailedReadAsStateRatherThanThrowing() = runTest {
        val client = client(failure = KmpClientException("service unavailable"))
        val state = ShelfScreenState(client, TestScope(testScheduler))

        state.loadBooksEditor("shelf-1")
        testScheduler.advanceUntilIdle()

        val load = state.state.value.booksEditor.load
        assertTrue(load is LoadState.Failed, "a failed read surfaces as state, not as a thrown exception")
        assertFalse(load.message().contains("service unavailable"), "the transport's own words must not reach a screen")
    }

    @Test
    fun keepsTheRowsAsTypedWhenTheSaveFailsSoItCanBePressedAgain() = runTest {
        val client = ShelfClient(replaceFailure = KmpClientException("forbidden"))
        client.books.add(KmpChildRow("id-0", mapOf("title" to "Dune")))
        val state = ShelfScreenState(client, TestScope(testScheduler))
        state.loadBooksEditor("shelf-1")
        testScheduler.advanceUntilIdle()

        state.addBooksRow()
        state.editBooksCell(1, "title", "Typed")
        state.saveBooksEditor("shelf-1")
        testScheduler.advanceUntilIdle()

        val editor = state.state.value.booksEditor
        assertTrue(editor.load is LoadState.Failed, "a refused save surfaces as state, not as a thrown exception")
        assertEquals(listOf("Dune", "Typed"), state.titles(), "what was typed must not be lost")
        assertFalse(editor.saving)
        assertFalse(editor.saved)
        assertTrue(editor.canSave(), "the person can press save again")
        assertEquals(1, client.books.size, "the server kept the list it had")
    }
}
