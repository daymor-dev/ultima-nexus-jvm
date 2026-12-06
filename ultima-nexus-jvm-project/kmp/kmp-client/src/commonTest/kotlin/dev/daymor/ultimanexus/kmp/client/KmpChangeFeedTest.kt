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

package dev.daymor.ultimanexus.kmp.client

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.respondError
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.Serializable

/** The entity a change feed in these tests carries. */
@Serializable internal data class Order(val id: String? = null, val reference: String? = null)

private fun change(id: Long, name: String, entityId: String, payload: String) =
    "id:$id\nevent:$name\ndata:{\"entityType\":\"Order\",\"entityId\":\"$entityId\",\"kind\":\"${name.uppercase()}\"," +
        "\"payload\":$payload}\n\n"

/** Tests that the wire format of `@ExposeStream` decodes into typed changes. */
class KmpChangeFeedTest {

    private val request = KmpClientRequest(KmpHttpMethod.GET, "orders", "/orders/stream")
    private val quick = KmpReconnectPolicy(initialPause = 1.seconds)

    private fun feed(vararg attempts: Attempt) = ScriptedTransport(*attempts).changeFeed<Order>(request, quick)

    @Test
    fun shouldDecodeCreatedUpdatedAndDeletedWithTheEntity() = runTest {
        val wire =
            change(10, "created", "a", "{\"id\":\"a\",\"reference\":\"A-1\"}") +
                change(11, "updated", "a", "{\"id\":\"a\",\"reference\":\"A-2\"}") +
                change(12, "deleted", "a", "null")

        val changes = feed(Attempt(chunks = listOf(wire))).take(3).toList()

        assertEquals(
            listOf(
                KmpChange.Created("a", Order("a", "A-1"), 10L),
                KmpChange.Updated("a", Order("a", "A-2"), 11L),
                KmpChange.Deleted("a", 12L),
            ),
            changes,
        )
    }

    @Test
    fun shouldDecodeATransitionAsAnUpdateOfTheRow() = runTest {
        val wire = change(20, "transitioned", "a", "{\"id\":\"a\",\"reference\":\"A-3\"}")

        val changes = feed(Attempt(chunks = listOf(wire))).take(1).toList()

        assertEquals(listOf(KmpChange.Updated("a", Order("a", "A-3"), 20L)), changes)
    }

    @Test
    fun shouldSurfaceResyncWithTheHeadSequenceAndReason() = runTest {
        val wire = "id:900\nevent:resync\ndata:{\"sequence\":900,\"reason\":\"replay-window-exceeded\"}\n\n"

        val resync = feed(Attempt(chunks = listOf(wire))).first()

        assertEquals(KmpChange.Resync("replay-window-exceeded", 900L), resync)
    }

    @Test
    fun shouldResumeFromTheResyncHeadAfterAReconnect() = runTest {
        val resync = "id:900\nevent:resync\ndata:{\"sequence\":900,\"reason\":\"replay-window-exceeded\"}\n\n"
        val transport =
            ScriptedTransport(
                Attempt(chunks = listOf(resync)),
                Attempt(chunks = listOf(change(901, "created", "b", "{\"id\":\"b\"}"))),
            )

        transport.changeFeed<Order>(request, quick).take(2).toList()

        assertEquals("900", transport.requests[1].headers["Last-Event-ID"])
    }

    @Test
    fun shouldIgnoreAnEventNameItDoesNotKnow() = runTest {
        val wire = "event:greeting\ndata:hello\n\n" + change(1, "created", "a", "{\"id\":\"a\"}")

        val first = feed(Attempt(chunks = listOf(wire))).first()

        assertIs<KmpChange.Created<Order>>(first)
    }

    @Test
    fun shouldFailWithAServerErrorWhenAKnownEventCannotBeRead() = runTest {
        val failure =
            assertFailsWith<KmpClientException> {
                feed(Attempt(chunks = listOf("id:1\nevent:created\ndata:not json\n\n"))).toList()
            }

        assertEquals(KmpFailureKind.SERVER_ERROR, failure.failure.kind)
        assertEquals(false, failure.failure.retryable)
    }

    @Test
    fun shouldFailWhenACreatedEventCarriesNoEntity() = runTest {
        assertFailsWith<KmpClientException> {
            feed(Attempt(chunks = listOf(change(1, "created", "a", "null")))).toList()
        }
    }

    // MockEngine answers on its own dispatcher, off the test scheduler: these tests run in real time, with pauses
    // short enough to cost nothing, rather than letting virtual time race a response that is still being produced.
    private suspend fun <T> realTime(block: suspend () -> T): T =
        withContext(Dispatchers.Default) { withTimeout(20.seconds) { block() } }

    private fun transport(engine: MockEngine): KtorClientTransport =
        KtorClientTransport(httpClient = HttpClient(engine), baseUrls = mapOf("orders" to "https://example.test/api"))

    private val eventStream = headersOf(HttpHeaders.ContentType, "text/event-stream")

    @Test
    fun shouldSendThroughTheTransportsBaseUrlAndResumeWithTheLastEventIdOnTheWire() = runTest {
        val seen = mutableListOf<io.ktor.client.request.HttpRequestData>()
        val engine = MockEngine { call ->
            seen += call
            respond(
                content = change(if (seen.size == 1) 5L else 6L, "created", "a", "{\"id\":\"a\"}"),
                headers = eventStream,
            )
        }

        realTime {
            transport(engine)
                .changeFeed<Order>(request, KmpReconnectPolicy(initialPause = 1.milliseconds))
                .take(2)
                .toList()
        }

        assertEquals("https://example.test/api/orders/stream", seen[0].url.toString())
        assertEquals("text/event-stream", seen[0].headers[HttpHeaders.Accept])
        assertEquals(null, seen[0].headers["Last-Event-ID"])
        assertEquals("5", seen[1].headers["Last-Event-ID"])
    }

    @Test
    fun shouldRetryAServerErrorAndEndWithUnauthenticatedWhenTheCredentialIsRejected() = runTest {
        var calls = 0
        val engine = MockEngine {
            calls++
            when (calls) {
                1 -> respondError(HttpStatusCode.ServiceUnavailable)
                2 -> respond(content = change(1, "created", "a", "{\"id\":\"a\"}"), headers = eventStream)
                else -> respondError(HttpStatusCode.Unauthorized)
            }
        }

        val failure = realTime {
            assertFailsWith<KmpClientException> {
                transport(engine).changeFeed<Order>(request, KmpReconnectPolicy(initialPause = 1.milliseconds)).toList()
            }
        }

        assertEquals(3, calls)
        assertEquals(KmpFailureKind.UNAUTHENTICATED, failure.failure.kind)
    }

    @Test
    fun shouldMapAConnectionThatCannotBeMadeToOfflineAfterTheConfiguredAttempts() = runTest {
        val engine = MockEngine { throw IllegalStateException("connection refused") }

        val failure = realTime {
            assertFailsWith<KmpClientException> {
                transport(engine)
                    .changeFeed<Order>(request, KmpReconnectPolicy(initialPause = 1.milliseconds, maxAttempts = 2))
                    .first()
            }
        }

        assertEquals(KmpFailureKind.OFFLINE, failure.failure.kind)
    }
}
