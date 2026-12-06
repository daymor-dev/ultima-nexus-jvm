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

package dev.daymor.ultimanexus.jvm.example.spring.frontend.multiplatform.frontend.compose

import dev.daymor.ultimanexus.jvm.example.spring.frontend.multiplatform.client.kmp.TicketClient
import dev.daymor.ultimanexus.kmp.client.KmpByteStream
import dev.daymor.ultimanexus.kmp.client.KmpClientRequest
import dev.daymor.ultimanexus.kmp.client.KmpClientTransport
import dev.daymor.ultimanexus.kmp.client.KmpHttpMethod
import dev.daymor.ultimanexus.kmp.client.KmpJson
import dev.daymor.ultimanexus.kmp.client.KmpResolvedRequest
import dev.daymor.ultimanexus.kmp.frontend.FieldError
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.KSerializer

/**
 * Drives the real generated state holder and offline repository against a fake transport.
 *
 * The runtime modules exercise checked-in copies of generator output; this suite exercises the very files the
 * annotation processor wrote into this module, so a generator change that breaks the actual pipeline — not just the
 * fixture — fails here, type-checked and executed on every target this module compiles for.
 */
class TicketScreenStateTest {

    /** A stand-in server: stores rows, answers reads from them, and records every request the generated client sent. */
    private class FakeServerTransport : KmpClientTransport {

        val rows = linkedMapOf<String, String>()

        val requests = mutableListOf<KmpClientRequest>()

        private var nextId = 1

        override suspend fun send(request: KmpClientRequest) {
            requests.add(request)
            if (request.method == KmpHttpMethod.DELETE) {
                rows.remove(request.pathVariables["id"])
            }
        }

        override suspend fun <T> sendForObject(request: KmpClientRequest, deserializer: KSerializer<T>): T? {
            requests.add(request)
            val body =
                when (request.method) {
                    KmpHttpMethod.GET ->
                        if (request.pathVariables.containsKey("id")) {
                            rows[request.pathVariables["id"]] ?: return null
                        } else {
                            rows.values.joinToString(",", "[", "]")
                        }
                    KmpHttpMethod.POST -> store("server-${nextId++}", request)
                    else -> store(request.pathVariables.getValue("id"), request)
                }
            return KmpJson.decodeFromString(deserializer, body)
        }

        // This suite drives the CRUD screens only. Both members below belong to the file
        // surface, which no assertion here reaches, so they fail loudly rather than answer
        // something plausible -- a fake that invents a body hides the test that should have
        // covered it.
        override suspend fun <T> sendForStream(request: KmpClientRequest, block: suspend (KmpByteStream) -> T): T =
            throw UnsupportedOperationException("the CRUD suite streams no file")

        override suspend fun resolve(request: KmpClientRequest): KmpResolvedRequest =
            throw UnsupportedOperationException("the CRUD suite resolves no file reference")

        private fun store(id: String, request: KmpClientRequest): String {
            val stored = "{\"id\":\"" + id + "\"," + request.body.orEmpty().removePrefix("{")
            rows[id] = stored
            return stored
        }
    }

    private fun TestScope.state(transport: FakeServerTransport): TicketScreenState {

        val client = TicketClient(transport)
        return TicketScreenState(TicketOfflineRepository(client), client, TestScope(testScheduler))
    }

    @Test
    fun refusesToSubmitAnInvalidFormAndSaysWhy() = runTest {
        val transport = FakeServerTransport()
        val state = state(transport)
        var done = false

        state.submit { done = true }
        testScheduler.advanceUntilIdle()

        assertFalse(done, "navigating away from an invalid form would silently drop the input")
        assertEquals(FieldError.REQUIRED, state.state.value.form.errors["title"])
        assertTrue(transport.requests.isEmpty(), "an invalid form must never reach the network")
    }

    @Test
    fun createsThroughTheQueueAndShowsWhatTheServerMadeOfIt() = runTest {
        val transport = FakeServerTransport()
        val state = state(transport)
        var done = false
        state.observe()

        state.editTitle("Printer jam")
        state.editPriority("2")
        state.submit { done = true }
        testScheduler.advanceUntilIdle()

        assertTrue(done, "a queued write is durable, so the screen may move on")
        assertTrue(transport.requests.any { it.method == KmpHttpMethod.POST }, "the sync pushed the create")
        assertEquals(listOf("Printer jam"), state.state.value.items.map { it.title })
        assertEquals(0, state.state.value.pending, "nothing is owed once the push landed")
    }

    @Test
    fun seedsTheFormFromTheStoredRowAndPushesAReplacement() = runTest {
        val transport = FakeServerTransport()
        transport.rows["1"] = "{\"id\":\"1\",\"title\":\"Roof leak\",\"priority\":3}"
        val state = state(transport)
        state.observe()
        state.sync()
        testScheduler.advanceUntilIdle()

        state.edit("1")
        testScheduler.advanceUntilIdle()
        assertEquals("Roof leak", state.state.value.form.title, "editing starts from what the record holds")
        assertEquals("3", state.state.value.form.priority, "a stored number edits as its text")

        state.editTitle("Roof fixed")
        state.submit()
        testScheduler.advanceUntilIdle()

        assertTrue(
            transport.requests.any { it.method == KmpHttpMethod.PUT && it.pathVariables["id"] == "1" },
            "submitting an edit must replace the record on the server",
        )
        assertFalse(
            transport.requests.any { it.method == KmpHttpMethod.POST },
            "an edit travelling as a create silently duplicates the record",
        )
        assertEquals(listOf("Roof fixed"), state.state.value.items.map { it.title })
    }

    @Test
    fun deletesLocallyAtOnceAndPushesTheRemoval() = runTest {
        val transport = FakeServerTransport()
        transport.rows["1"] = "{\"id\":\"1\",\"title\":\"Done already\"}"
        val state = state(transport)
        state.observe()
        state.sync()
        testScheduler.advanceUntilIdle()

        state.delete("1")
        testScheduler.advanceUntilIdle()

        assertTrue(transport.requests.any { it.method == KmpHttpMethod.DELETE }, "the removal reached the server")
        assertTrue(state.state.value.items.isEmpty())
    }

    // An offline list reads the rows the device holds, so its filters narrow those rows: a value within a filter is
    // "any of", and two filters must both match.
    @Test
    fun narrowsTheRowsTheDeviceHoldsToTheChosenValues() = runTest {
        val transport = FakeServerTransport()
        transport.rows["1"] = "{\"id\":\"1\",\"title\":\"Outage\",\"severity\":\"CRITICAL\",\"team\":{\"id\":\"ops\"}}"
        transport.rows["2"] = "{\"id\":\"2\",\"title\":\"Typo\",\"severity\":\"MINOR\",\"team\":{\"id\":\"docs\"}}"
        transport.rows["3"] = "{\"id\":\"3\",\"title\":\"Slow page\",\"severity\":\"MAJOR\",\"team\":{\"id\":\"ops\"}}"
        val state = state(transport)
        state.observe()
        state.sync()
        testScheduler.advanceUntilIdle()

        state.toggleFilter("severity", "CRITICAL")
        state.toggleFilter("severity", "MAJOR")
        assertEquals(listOf("Outage", "Slow page"), state.state.value.items.map { it.title }, "any of the chosen")

        state.toggleFilter("team", "docs")
        assertEquals(emptyList(), state.state.value.items.map { it.title }, "every filter at once")
        assertEquals(3, state.state.value.filter.count, "the button counts chosen values, not matching rows")

        state.clearFilter()
        assertEquals(3, state.state.value.items.size, "clearing shows every row again")
    }

    // The escalation step is a position within the chosen team: sent under no team, it would mean nothing.
    @Test
    fun clearsTheEscalationStepWhenTheTeamIsCleared() = runTest {
        val state = state(FakeServerTransport())

        state.editTeam("ops")
        state.editEscalationStep("2")
        assertEquals(2, state.state.value.form.escalationStepValue)

        state.editTeam("")

        assertEquals("", state.state.value.form.escalationStep)
        assertEquals(null, state.state.value.form.escalationStepValue, "nothing is sent for a hidden field")
    }
}
