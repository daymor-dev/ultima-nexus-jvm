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

import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow

/**
 * Subscribes to a server-sent-events endpoint and keeps the subscription alive.
 *
 * The request goes through this transport's [KmpClientTransport.sendForStream], so the base URL, the credential and the
 * failure mapping are the transport's own. The returned flow is cold: each collection opens its own connection, and
 * cancelling the collector closes it — the subscription lives in the collector's scope, so a screen or a signed-out
 * session that cancels its scope leaves nothing running.
 *
 * When the connection ends or fails, the flow reconnects as [policy] describes, sending the id of the last event it
 * delivered as `Last-Event-ID` so the server can resume instead of replaying. A failure [policy] does not allow
 * retrying ends the flow by throwing the [KmpClientException]; a throwing collector never causes a reconnect.
 *
 * ```kotlin
 * transport.serverSentEvents(request).collect { event -> render(event.event, event.data) }
 * ```
 *
 * @param request the request opening the stream; its `Accept` and `Last-Event-ID` headers are set here.
 * @param policy how to reconnect.
 * @param resumeFrom the event id to resume after on the first connection, for a caller that kept it from a previous
 *   run.
 * @param onConnection told when the stream is connected and when it is lost, in order.
 * @return the events, in order, across reconnections.
 */
public fun KmpClientTransport.serverSentEvents(
    request: KmpClientRequest,
    policy: KmpReconnectPolicy = KmpReconnectPolicy(),
    resumeFrom: String? = null,
    onConnection: (KmpStreamConnection) -> Unit = {},
): Flow<KmpSseEvent> = channelFlow {
    var lastEventId = resumeFrom
    var pause = policy.initialPause
    var failures = 0
    while (true) {
        var failure: KmpClientException? = null
        var hinted = false
        try {
            sendForStream(streamRequest(request, lastEventId, policy)) { stream ->
                failures = 0
                pause = policy.initialPause
                onConnection(KmpStreamConnection.Connected)
                val parser = KmpSseParser()
                val buffer = ByteArray(STREAM_BUFFER_BYTES)
                while (true) {
                    val read = stream.readChunk(buffer)
                    if (read < 0) {
                        break
                    }
                    for (event in parser.accept(buffer, read)) {
                        event.id?.let { lastEventId = it }
                        send(event)
                    }
                    parser.retryMillis?.let { hint ->
                        pause = hint.milliseconds.coerceAtMost(policy.maxPause)
                        hinted = true
                    }
                }
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (lost: KmpClientException) {
            failure = lost
        } catch (@Suppress("TooGenericExceptionCaught") other: Throwable) {
            failure =
                KmpClientException(
                    "The stream was lost: " + other.message,
                    KmpFailure(KmpFailureKind.OFFLINE, other.message),
                    other,
                )
        }
        if (failure != null) {
            failures++
            val giveUp =
                !policy.retryable(failure.failure) || (policy.maxAttempts != null && failures >= policy.maxAttempts)
            if (giveUp) {
                throw failure
            }
        }
        onConnection(KmpStreamConnection.Reconnecting(failure?.failure, failures, pause))
        delay(pause)
        if (!hinted) {
            pause = policy.grown(pause)
        }
    }
}

private fun streamRequest(
    request: KmpClientRequest,
    lastEventId: String?,
    policy: KmpReconnectPolicy,
): KmpClientRequest =
    request.copy(
        headers =
            request.headers +
                buildMap {
                    put("Accept", EVENT_STREAM)
                    lastEventId?.let { put("Last-Event-ID", it) }
                },
        timeouts = request.timeouts ?: policy.timeouts,
    )

private const val EVENT_STREAM = "text/event-stream"
private const val STREAM_BUFFER_BYTES = 4_096
