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

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.KSerializer as Serializer

/** What one connection attempt of a [ScriptedTransport] does. */
internal class Attempt(
    val failure: Throwable? = null,
    val chunks: List<String> = emptyList(),
    val hang: Boolean = false,
    val endsWith: Throwable? = null,
)

/** A transport whose connections follow a script, recording every request and every connection it closed. */
internal class ScriptedTransport(private vararg val attempts: Attempt) : KmpClientTransport {

    val requests = mutableListOf<KmpClientRequest>()
    var open = 0
        private set

    override suspend fun send(request: KmpClientRequest): Unit = error("not used")

    override suspend fun <T> sendForObject(request: KmpClientRequest, deserializer: Serializer<T>): T? =
        error("not used")

    override suspend fun resolve(request: KmpClientRequest): KmpResolvedRequest = error("not used")

    override suspend fun <T> sendForStream(request: KmpClientRequest, block: suspend (KmpByteStream) -> T): T {
        val attempt = attempts.getOrNull(requests.size) ?: Attempt(hang = true)
        requests += request
        attempt.failure?.let { throw it }
        open++
        try {
            val result = block(ChunkStream(attempt.chunks.map { it.encodeToByteArray() }))
            if (attempt.hang) {
                awaitCancellation()
            }
            attempt.endsWith?.let { throw it }

            return result
        } finally {
            open--
        }
    }
}

private class ChunkStream(private val chunks: List<ByteArray>) : KmpByteStream {

    private var next = 0
    override val contentLength: Long? = null
    override val contentType: String? = "text/event-stream"

    override suspend fun readChunk(destination: ByteArray, offset: Int, length: Int): Int {
        val chunk = chunks.getOrNull(next++) ?: return -1
        chunk.copyInto(destination, offset)

        return chunk.size
    }
}

internal fun offline(): KmpClientException = KmpClientException("down", KmpFailure(KmpFailureKind.OFFLINE, "down"))

internal fun event(id: Long, name: String = "updated", data: String = "{}") = "id:$id\nevent:$name\ndata:$data\n\n"

/** Tests the reconnecting reader on top of the transport's stream seam. */
class KmpServerSentEventsTest {

    private val request = KmpClientRequest(KmpHttpMethod.GET, "orders", "/orders/stream")
    private val quick = KmpReconnectPolicy(initialPause = 1.seconds, maxPause = 8.seconds)

    @Test
    fun shouldOpenTheStreamAcceptingEventStreamWithoutResumeIdFirst() = runTest {
        val transport = ScriptedTransport(Attempt(chunks = listOf(event(1))))

        transport.serverSentEvents(request, quick).first()

        assertEquals("text/event-stream", transport.requests.single().headers["Accept"])
        assertEquals(null, transport.requests.single().headers["Last-Event-ID"])
    }

    @Test
    fun shouldDeliverEventsInOrderAcrossChunksOfOneConnection() = runTest {
        val wire = event(1, data = "a") + event(2, data = "b")
        val transport = ScriptedTransport(Attempt(chunks = listOf(wire.take(10), wire.drop(10))))

        val events = transport.serverSentEvents(request, quick).take(2).toList()

        assertEquals(listOf("a", "b"), events.map { it.data })
    }

    @Test
    fun shouldReconnectAfterACleanEndSendingTheLastEventIdAsLastEventId() = runTest {
        val transport =
            ScriptedTransport(Attempt(chunks = listOf(event(5), event(6))), Attempt(chunks = listOf(event(7))))

        val events = transport.serverSentEvents(request, quick).take(3).toList()

        assertEquals(listOf("5", "6", "7"), events.map { it.id })
        assertEquals("6", transport.requests[1].headers["Last-Event-ID"])
    }

    @Test
    fun shouldResumeFromTheIdTheCallerKeptWhenItFirstConnects() = runTest {
        val transport = ScriptedTransport(Attempt(chunks = listOf(event(100))))

        transport.serverSentEvents(request, quick, resumeFrom = "99").first()

        assertEquals("99", transport.requests.single().headers["Last-Event-ID"])
    }

    @Test
    fun shouldReconnectAfterAConnectionDropsMidStream() = runTest {
        val transport =
            ScriptedTransport(
                Attempt(chunks = listOf(event(1)), endsWith = offline()),
                Attempt(chunks = listOf(event(2))),
            )

        val ids = transport.serverSentEvents(request, quick).take(2).toList().map { it.id }

        assertEquals(listOf("1", "2"), ids)
        assertEquals("1", transport.requests[1].headers["Last-Event-ID"])
    }

    @Test
    fun shouldGrowThePauseExponentiallyToTheCeilingWhileTheServerStaysDown() = runTest {
        val transport =
            ScriptedTransport(*Array(6) { Attempt(failure = offline()) }, Attempt(chunks = listOf(event(1))))
        val pauses = mutableListOf<Duration>()

        transport
            .serverSentEvents(request, quick) { state ->
                if (state is KmpStreamConnection.Reconnecting) pauses += state.pause
            }
            .first()

        // The producer may already have lost the connection again when the collector's cancellation arrives.
        assertEquals(listOf(1, 2, 4, 8, 8, 8).map { it.seconds }, pauses.take(6))
    }

    @Test
    fun shouldStartThePauseOverOnceAConnectionIsAccepted() = runTest {
        val transport =
            ScriptedTransport(
                Attempt(failure = offline()),
                Attempt(failure = offline()),
                Attempt(chunks = listOf(event(1))),
                Attempt(failure = offline()),
                Attempt(chunks = listOf(event(2))),
            )
        val pauses = mutableListOf<Duration>()

        transport
            .serverSentEvents(request, quick) { state ->
                if (state is KmpStreamConnection.Reconnecting) pauses += state.pause
            }
            .take(2)
            .toList()

        assertEquals(listOf(1, 2, 1, 2).map { it.seconds }, pauses.take(4))
    }

    @Test
    fun shouldWaitTheRealPauseBetweenAttempts() = runTest {
        val transport = ScriptedTransport(Attempt(failure = offline()), Attempt(chunks = listOf(event(1))))

        transport.serverSentEvents(request, quick).first()

        assertEquals(1_000L, testScheduler.currentTime)
    }

    @Test
    fun shouldReportConnectedAndThenReconnectingInOrder() = runTest {
        val transport = ScriptedTransport(Attempt(chunks = listOf(event(1))), Attempt(chunks = listOf(event(2))))
        val states = mutableListOf<KmpStreamConnection>()

        transport.serverSentEvents(request, quick) { states += it }.take(2).toList()

        assertEquals(
            listOf(
                KmpStreamConnection.Connected,
                KmpStreamConnection.Reconnecting(null, 0, 1.seconds),
                KmpStreamConnection.Connected,
            ),
            states.take(3),
        )
    }

    @Test
    fun shouldFollowTheServersRetryHintForThePauseButNeverPastTheCeiling() = runTest {
        val transport =
            ScriptedTransport(
                Attempt(chunks = listOf("retry: 3000\n\n", event(1))),
                Attempt(chunks = listOf("retry: 60000\n\n", event(2))),
                Attempt(chunks = listOf(event(3))),
            )
        val pauses = mutableListOf<Duration>()

        transport
            .serverSentEvents(request, quick) { state ->
                if (state is KmpStreamConnection.Reconnecting) pauses += state.pause
            }
            .take(3)
            .toList()

        assertEquals(listOf(3.seconds, 8.seconds), pauses.take(2))
    }

    @Test
    fun shouldEndWithTheFailureWhenItIsNotWorthRetrying() = runTest {
        val rejected = KmpClientException("no", KmpFailure(KmpFailureKind.UNAUTHENTICATED), status = 401)
        val transport = ScriptedTransport(Attempt(failure = rejected))

        val failure = assertFailsWith<KmpClientException> { transport.serverSentEvents(request, quick).toList() }

        assertEquals(KmpFailureKind.UNAUTHENTICATED, failure.failure.kind)
        assertEquals(1, transport.requests.size)
    }

    @Test
    fun shouldEndAfterTheConfiguredNumberOfFailedAttemptsInARow() = runTest {
        val transport = ScriptedTransport(*Array(5) { Attempt(failure = offline()) })

        assertFailsWith<KmpClientException> {
            transport.serverSentEvents(request, quick.copy(maxAttempts = 3)).toList()
        }

        assertEquals(3, transport.requests.size)
    }

    @Test
    fun shouldTreatAnyOtherThrowableAsALostConnection() = runTest {
        val transport =
            ScriptedTransport(Attempt(failure = IllegalStateException("socket")), Attempt(chunks = listOf(event(1))))

        assertEquals("1", transport.serverSentEvents(request, quick).first().id)
        assertEquals(2, transport.requests.size)
    }

    @Test
    fun shouldAskTheRequestToStayOpenAsLongAsTheSubscription() = runTest {
        val transport = ScriptedTransport(Attempt(chunks = listOf(event(1))))

        transport.serverSentEvents(request, quick).first()

        assertEquals(Duration.INFINITE, transport.requests.single().timeouts?.requestTimeout)
    }

    @Test
    fun shouldCloseTheConnectionAndStopWhenTheCollectorIsCancelled() = runTest {
        val transport = ScriptedTransport(Attempt(chunks = listOf(event(1)), hang = true))
        val received = CompletableDeferred<KmpSseEvent>()

        val collecting = launch { transport.serverSentEvents(request, quick).collect { received.complete(it) } }
        received.await()
        assertEquals(1, transport.open)
        collecting.cancelAndJoin()
        advanceUntilIdle()

        assertEquals(0, transport.open)
        assertEquals(1, transport.requests.size)
    }

    @Test
    fun shouldNotReconnectBecauseTheCollectorThrew() = runTest {
        val transport = ScriptedTransport(Attempt(chunks = listOf(event(1))), Attempt(chunks = listOf(event(2))))

        assertFailsWith<IllegalStateException> {
            transport.serverSentEvents(request, quick).collect { error("collector failed") }
        }

        assertEquals(1, transport.requests.size)
        assertEquals(0, transport.open)
    }

    @Test
    fun shouldLeaveNoCoroutineRunningWhenTheScopeIsCancelledWhileWaitingToReconnect() = runTest {
        val transport = ScriptedTransport(Attempt(failure = offline()), Attempt(failure = offline()))
        val job = async(start = CoroutineStart.UNDISPATCHED) { transport.serverSentEvents(request, quick).toList() }

        job.cancel()
        advanceUntilIdle()

        assertTrue(job.isCancelled)
        assertEquals(1, transport.requests.size)
    }
}
