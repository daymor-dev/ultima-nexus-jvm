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
import dev.daymor.ultimanexus.kmp.client.IDEMPOTENCY_IN_FLIGHT_CODE
import dev.daymor.ultimanexus.kmp.client.KmpByteStream
import dev.daymor.ultimanexus.kmp.client.KmpClientException
import dev.daymor.ultimanexus.kmp.client.KmpClientRequest
import dev.daymor.ultimanexus.kmp.client.KmpClientTransport
import dev.daymor.ultimanexus.kmp.client.KmpFailure
import dev.daymor.ultimanexus.kmp.client.KmpFailureKind
import dev.daymor.ultimanexus.kmp.client.KmpHttpMethod
import dev.daymor.ultimanexus.kmp.client.KmpJson
import dev.daymor.ultimanexus.kmp.client.KmpProblem
import dev.daymor.ultimanexus.kmp.client.KmpResolvedRequest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.KSerializer

/**
 * The idempotency key on the wire, through the files the annotation processor wrote into this module: the key minted
 * when a ticket is queued is the `Idempotency-Key` header of every attempt to send it, and the server's in-flight
 * refusal is waited out with the same key rather than counted against the ticket.
 */
class OfflineIdempotencyKeyTest {

    /** A stand-in server that can refuse the next writes with scripted failures and records every request. */
    private class RecordingTransport : KmpClientTransport {

        val rows = linkedMapOf<String, String>()

        val requests = mutableListOf<KmpClientRequest>()

        val refusals = ArrayDeque<KmpClientException>()

        override suspend fun send(request: KmpClientRequest) {
            requests.add(request)
            refusals.removeFirstOrNull()?.let { throw it }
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
                    else -> {
                        refusals.removeFirstOrNull()?.let { throw it }
                        store(request.pathVariables["id"] ?: "server-1", request)
                    }
                }
            return KmpJson.decodeFromString(deserializer, body)
        }

        override suspend fun <T> sendForStream(request: KmpClientRequest, block: suspend (KmpByteStream) -> T): T =
            throw UnsupportedOperationException("this suite streams no file")

        override suspend fun resolve(request: KmpClientRequest): KmpResolvedRequest =
            throw UnsupportedOperationException("this suite resolves no file reference")

        private fun store(id: String, request: KmpClientRequest): String {
            val stored = "{\"id\":\"" + id + "\"," + request.body.orEmpty().removePrefix("{")
            rows[id] = stored
            return stored
        }

        fun keysOf(method: KmpHttpMethod): List<String?> =
            requests.filter { it.method == method }.map { it.headers["Idempotency-Key"] }
    }

    private fun TestScope.state(transport: RecordingTransport): TicketScreenState {
        val client = TicketClient(transport)
        return TicketScreenState(TicketOfflineRepository(client), client, TestScope(testScheduler))
    }

    private fun offline() = KmpClientException("offline", KmpFailure(KmpFailureKind.OFFLINE))

    @Test
    fun sendsTheSameKeyOnEveryAttemptToSendOneTicket() = runTest {
        val transport = RecordingTransport()
        transport.refusals.add(offline())
        val state = state(transport)
        state.observe()

        state.editTitle("Printer jam")
        state.submit()
        testScheduler.advanceUntilIdle()
        state.sync()
        testScheduler.advanceUntilIdle()

        val keys = transport.keysOf(KmpHttpMethod.POST)
        assertTrue(keys.size >= 2, "the first attempt failed offline and a later one landed")
        assertNotNull(keys.first(), "a create carries an Idempotency-Key")
        assertTrue(keys.first().orEmpty().matches(Regex("\"[0-9a-f-]{36}\"")), "a quoted UUID, as the draft shows")
        assertEquals(1, keys.toSet().size, "a retry with another key would be a second ticket")
        assertEquals(0, state.state.value.pending)
    }

    @Test
    fun sendsAKeyOfItsOwnWithEveryWrite() = runTest {
        val transport = RecordingTransport()
        transport.rows["1"] = "{\"id\":\"1\",\"title\":\"Roof leak\",\"priority\":3}"
        val state = state(transport)
        state.observe()
        state.sync()
        testScheduler.advanceUntilIdle()

        state.edit("1")
        testScheduler.advanceUntilIdle()
        state.editTitle("Roof fixed")
        state.submit()
        testScheduler.advanceUntilIdle()
        state.edit("1")
        testScheduler.advanceUntilIdle()
        state.editTitle("Roof fixed twice")
        state.submit()
        testScheduler.advanceUntilIdle()

        val keys = transport.keysOf(KmpHttpMethod.PUT)
        assertEquals(2, keys.size)
        assertNotNull(keys.first())
        assertNotEquals(keys.first(), keys.last(), "two different edits are two writes")
    }

    @Test
    fun waitsOutAnInFlightDuplicateWithTheSameKeyAndCountsNoAttempt() = runTest {
        val transport = RecordingTransport()
        transport.refusals.add(
            KmpClientException(
                "duplicate in flight",
                KmpFailure(KmpFailureKind.CONFLICT),
                status = 409,
                problem = KmpProblem(status = 409, code = IDEMPOTENCY_IN_FLIGHT_CODE),
                retryAfter = 1.seconds,
            )
        )
        val state = state(transport)
        state.observe()

        state.editTitle("Printer jam")
        state.submit()
        testScheduler.advanceUntilIdle()

        val keys = transport.keysOf(KmpHttpMethod.POST)
        assertEquals(2, keys.size, "the duplicate was sent again after the server's Retry-After")
        assertEquals(1, keys.toSet().size)
        assertTrue(testScheduler.currentTime >= 1_000L, "the engine waited the second the server asked for")
        assertEquals(0, state.state.value.pending)
        assertEquals(listOf("Printer jam"), state.state.value.items.map { it.title })
    }
}
