/*
 * Copyright (C) 2026 daymor.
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

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.test.runTest

/** Tests that a rejected call exposes the status, the RFC 9457 problem members and `Retry-After` as typed values. */
class ProblemFieldsTest {

    private fun rejecting(
        status: HttpStatusCode,
        body: String,
        vararg headers: Pair<String, String>,
    ): KtorClientTransport =
        KtorClientTransport(
            httpClient =
                kmpHttpClient(
                    MockEngine {
                        respond(
                            content = body,
                            status = status,
                            headers = headersOf(*headers.map { it.first to listOf(it.second) }.toTypedArray()),
                        )
                    }
                ),
            baseUrls = mapOf("ai" to "https://example.test"),
        )

    private fun request() = KmpClientRequest(method = KmpHttpMethod.GET, service = "ai", pathTemplate = "/playlists")

    @Test
    fun shouldExposeStatusCodeExtensionsAndRetryAfterWhenServerAnswersWithAProblem() = runTest {
        val transport =
            rejecting(
                HttpStatusCode.ServiceUnavailable,
                """{"type":"https://example.test/problems/quota","title":"Unavailable","status":503,""" +
                    """"detail":"Quota used","code":"ai_quota_exhausted","resumeAt":"2026-10-12T00:00:00Z"}""",
                HttpHeaders.RetryAfter to "120",
            )

        val rejected = assertFailsWith<KmpClientException> { transport.send(request()) }

        assertEquals(503, rejected.status)
        assertEquals("ai_quota_exhausted", rejected.problemCode)
        assertEquals("Quota used", rejected.problem?.detail)
        assertEquals("https://example.test/problems/quota", rejected.problem?.type)
        assertEquals("2026-10-12T00:00:00Z", rejected.problem?.extension("resumeAt"))
        assertEquals(120.seconds, rejected.retryAfter)
    }

    @Test
    fun shouldKeepStatusAndLeaveProblemEmptyWhenBodyIsNotAProblemDocument() = runTest {
        val rejected =
            assertFailsWith<KmpClientException> {
                rejecting(HttpStatusCode.BadGateway, "<html>bad</html>").send(request())
            }

        assertEquals(502, rejected.status)
        assertNull(rejected.problem)
        assertNull(rejected.retryAfter)
    }

    @Test
    fun shouldIgnoreRetryAfterGivenAsHttpDate() = runTest {
        val rejected =
            assertFailsWith<KmpClientException> {
                rejecting(HttpStatusCode.TooManyRequests, "", HttpHeaders.RetryAfter to "Wed, 21 Oct 2026 07:28:00 GMT")
                    .send(request())
            }

        assertEquals(429, rejected.status)
        assertNull(rejected.retryAfter)
    }

    @Test
    fun shouldLeaveStatusEmptyWhenNoResponseArrived() {
        val failure = KmpClientException("offline")

        assertNull(failure.status)
        assertNull(failure.problemCode)
    }
}
