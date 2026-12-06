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

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.respondError
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

/**
 * Tests that a generated client can reach a secured backend.
 *
 * The combination this covers — a typed client against an endpoint that requires a credential — is the normal shape of
 * a real application, and every one of these assertions fails against a transport that has no credential concept.
 */
class AuthenticatedClientTest {

    private companion object {

        /** The logical service every request targets. */
        private const val SERVICE = "tracks"

        /** The base URL the transport resolves that service to. */
        private const val BASE_URL = "https://example.test"

        /** The credential a signed-in application holds. */
        private val VALID = KmpToken(accessToken = "valid-access", refreshToken = "refresh")

        /** The credential the server has stopped accepting. */
        private val EXPIRED = KmpToken(accessToken = "expired-access", refreshToken = "refresh")
    }

    private fun request(): KmpClientRequest =
        KmpClientRequest(method = KmpHttpMethod.GET, service = SERVICE, pathTemplate = "/tracks")

    private fun transport(
        credentials: KmpClientCredentials?,
        logger: KmpClientLogger? = null,
        handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData,
    ): KtorClientTransport =
        KtorClientTransport(
            httpClient = kmpHttpClient(MockEngine(handler), credentials = credentials, logger = logger),
            baseUrls = mapOf(SERVICE to BASE_URL),
        )

    /**
     * Stands in for whatever the platform's engine raises when it cannot connect.
     *
     * Named rather than reusing a platform type because none is common to every target — which is exactly the reason
     * the transport classifies by name.
     */
    private class ConnectException(message: String) : RuntimeException(message)

    private fun holding(token: KmpToken?): KmpClientCredentials =
        object : KmpClientCredentials {
            override suspend fun current(): KmpToken? = token
        }

    @Test
    fun shouldSendBearerTokenWhenCredentialsSupplyOne() = runTest {
        var seen: String? = null
        val transport =
            transport(credentials = holding(VALID)) { call ->
                seen = call.headers[HttpHeaders.Authorization]
                respond(content = "[]", status = HttpStatusCode.OK)
            }

        transport.send(request())

        assertEquals("Bearer ${VALID.accessToken}", seen)
    }

    @Test
    fun shouldSendNoAuthorizationHeaderWhenUnauthenticated() = runTest {
        var seen: String? = "unset"
        val transport =
            transport(credentials = holding(null)) { call ->
                seen = call.headers[HttpHeaders.Authorization]
                respond(content = "[]", status = HttpStatusCode.OK)
            }

        transport.send(request())

        assertNull(seen)
    }

    @Test
    fun shouldRefreshAndRetryWhenServerRejectsTheToken() = runTest {
        val sent = mutableListOf<String>()
        val credentials =
            object : KmpClientCredentials {
                override suspend fun current(): KmpToken = EXPIRED

                override suspend fun refreshed(expired: KmpToken): KmpToken = VALID
            }
        val transport =
            transport(credentials) { call ->
                val header = call.headers[HttpHeaders.Authorization].orEmpty()
                sent += header
                if (header == "Bearer ${VALID.accessToken}") {
                    respond(content = "[]", status = HttpStatusCode.OK)
                } else {
                    respondError(HttpStatusCode.Unauthorized, content = "")
                }
            }

        transport.send(request())

        assertEquals(listOf("Bearer ${EXPIRED.accessToken}", "Bearer ${VALID.accessToken}"), sent)
    }

    @Test
    fun shouldSurfaceUnauthorizedWhenTheSessionCannotBeRenewed() = runTest {
        val credentials =
            object : KmpClientCredentials {
                override suspend fun current(): KmpToken = EXPIRED

                override suspend fun refreshed(expired: KmpToken): KmpToken? = null
            }
        val transport = transport(credentials) { respondError(HttpStatusCode.Unauthorized) }

        val failure = assertFailsWith<KmpClientException> { transport.send(request()) }

        assertTrue(failure.message?.contains("401") == true, failure.message)
    }

    @Test
    fun shouldReportAnUnreachableServerAsOfflineWhateverTheEngineThrew() = runTest {
        // The engine's own exception type differs per platform and shares no supertype: OkHttp
        // raises java.io.IOException, which a kotlinx.io.IOException catch misses entirely.
        val transport = transport(credentials = null) { throw ConnectException("Failed to connect") }

        val failure = assertFailsWith<KmpClientException> { transport.send(request()) }

        assertEquals(KmpFailureKind.OFFLINE, failure.failure.kind)
        assertEquals("You appear to be offline. Your changes are saved on this device.", failure.failure.userMessage())
    }

    @Test
    fun shouldNeverPutTheEnginesOwnWordsOnAScreen() = runTest {
        val transport =
            transport(credentials = null) { throw ConnectException("Failed to connect to localhost/127.0.0.1:8080") }

        val failure = assertFailsWith<KmpClientException> { transport.send(request()) }

        assertTrue(failure.message.orEmpty().contains("127.0.0.1"), "the detail is kept for the log")
        assertTrue(!failure.failure.userMessage().contains("127.0.0.1"), "and never rendered")
    }

    @Test
    fun shouldLogTheCallWhenALoggerIsSupplied() = runTest {
        val lines = mutableListOf<String>()
        val transport =
            transport(credentials = holding(VALID), logger = { message -> lines += message }) {
                respond(content = "[]", status = HttpStatusCode.OK)
            }

        transport.send(request())

        assertTrue(lines.isNotEmpty(), "a supplied logger must receive the call")
    }

    @Test
    fun shouldNotRenewATokenTheServerOnlyFoundTooOldToAuthenticate() = runTest {
        var renewals = 0
        val credentials =
            object : KmpClientCredentials {
                override suspend fun current(): KmpToken = VALID

                override suspend fun refreshed(expired: KmpToken): KmpToken? {
                    renewals++

                    return null
                }
            }
        val transport =
            transport(credentials) {
                respondError(
                    HttpStatusCode.Unauthorized,
                    headers =
                        headersOf(
                            HttpHeaders.WWWAuthenticate,
                            "Bearer error=\"insufficient_user_authentication\", max_age=300",
                        ),
                )
            }

        val failure = assertFailsWith<KmpClientException> { transport.send(request()) }

        assertEquals(401, failure.status)
        assertEquals(0, renewals, "a step-up refusal must not rotate the refresh token")
    }

    private class CountingCredentials(override val isDynamic: Boolean) : KmpClientCredentials {

        var reads = 0

        override suspend fun current(): KmpToken {
            reads++

            return KmpToken("token-$reads")
        }
    }

    @Test
    fun shouldAskADynamicSourceBeforeEveryRequest() = runTest {
        val seen = mutableListOf<String?>()
        val credentials = CountingCredentials(isDynamic = true)
        val transport =
            transport(credentials) { call ->
                seen += call.headers[HttpHeaders.Authorization]
                respond(content = "[]", status = HttpStatusCode.OK)
            }

        transport.send(request())
        transport.send(request())

        assertEquals(listOf<String?>("Bearer token-1", "Bearer token-2"), seen)
    }

    @Test
    fun shouldAskAStaticSourceOnlyOnce() = runTest {
        val credentials = CountingCredentials(isDynamic = false)
        val transport = transport(credentials) { respond(content = "[]", status = HttpStatusCode.OK) }

        transport.send(request())
        transport.send(request())

        assertEquals(1, credentials.reads, "a source that never says it changes is not asked for every request")
    }
}
