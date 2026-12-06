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
import kotlin.js.JsException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest

// What a browser's fetch does when the network is down: it rejects with a TypeError.
private fun rejectedStreamFetch(): Unit = js("{ throw new TypeError('Failed to fetch'); }")

/** Tests that a stream a browser cannot open ends as an offline failure, the `JsException` kept as its cause. */
class BrowserStreamFailureTest {

    @Test
    fun shouldReportARejectedFetchOfTheStreamAsOffline() = runTest {
        val transport =
            KtorClientTransport(
                httpClient =
                    HttpClient(
                        MockEngine {
                            rejectedStreamFetch()
                            error("unreachable: the fetch rejected")
                        }
                    ),
                baseUrls = mapOf("orders" to "https://example.test"),
            )
        val request = KmpClientRequest(KmpHttpMethod.GET, "orders", "/orders/stream")

        val failure =
            assertFailsWith<KmpClientException> {
                transport
                    .serverSentEvents(request, KmpReconnectPolicy(initialPause = 1.milliseconds, maxAttempts = 1))
                    .first()
            }

        assertEquals(KmpFailureKind.OFFLINE, failure.failure.kind)
        assertIs<JsException>(failure.cause)
    }
}
