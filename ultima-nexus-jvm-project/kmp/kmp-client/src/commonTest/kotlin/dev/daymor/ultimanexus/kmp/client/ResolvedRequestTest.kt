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
import io.ktor.http.HttpStatusCode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

/**
 * Resolving a request instead of sending it, for a payload something else fetches.
 *
 * A platform media player, an image view or a download manager opens its own connection and issues its own range
 * requests. It needs the reference the transport would have used, which is otherwise unreachable: base URLs and the
 * credential source are the transport's own.
 */
class ResolvedRequestTest {

    @Test
    fun shouldResolveTheServiceAndExpandThePathWithoutSending() = runTest {
        var sent = false
        val transport = transportWith(token = null) { sent = true }

        val resolved = transport.resolve(fileRequest())

        assertEquals("$BASE_URL/companies/$ID/files/$FILE_ID", resolved.url)
        assertFalse(sent, "resolving must not issue a request")
    }

    @Test
    fun shouldCarryTheCredentialAsABearerHeader() = runTest {
        val transport = transportWith(token = "abc123")

        val resolved = transport.resolve(fileRequest())

        assertEquals("Bearer abc123", resolved.headers["Authorization"])
    }

    @Test
    fun shouldResolveWithTheCredentialTheClientSendsWith() = runTest {
        // One source: a resolved request can never carry a token other than the one sent calls carry,
        // nor none while they succeed.
        var sentAuthorization: String? = null
        val transport =
            KtorClientTransport(
                httpClient =
                    kmpHttpClient(
                        MockEngine { call ->
                            sentAuthorization = call.headers["Authorization"]
                            respond("", HttpStatusCode.OK)
                        },
                        credentials =
                            object : KmpClientCredentials {
                                override suspend fun current(): KmpToken = KmpToken(accessToken = "shared")
                            },
                    ),
                baseUrls = mapOf(SERVICE to BASE_URL),
            )

        transport.send(fileRequest())

        assertEquals(sentAuthorization, transport.resolve(fileRequest()).headers["Authorization"])
    }

    @Test
    fun shouldReadTheCredentialOnEveryResolution() = runTest {
        // A reference resolved now may be fetched much later. A cached token would be the wrong one
        // by then, and the fetch would fail with a 401 the caller cannot explain.
        var issued = 0
        val credentials =
            object : KmpClientCredentials {
                override suspend fun current(): KmpToken {
                    issued += 1

                    return KmpToken(accessToken = "token-$issued")
                }
            }
        val transport =
            KtorClientTransport(
                httpClient = kmpHttpClient(MockEngine { respond("", HttpStatusCode.OK) }, credentials = credentials),
                baseUrls = mapOf(SERVICE to BASE_URL),
            )

        assertEquals("Bearer token-1", transport.resolve(fileRequest()).headers["Authorization"])
        assertEquals("Bearer token-2", transport.resolve(fileRequest()).headers["Authorization"])
    }

    @Test
    fun shouldCarryNoCredentialForAnUnsecuredBackend() = runTest {
        // Null rather than an empty header: the fetch then goes unauthenticated and the server
        // answers, which is the honest outcome and what a sign-in prompt is driven from.
        val transport = transportWith(token = null)

        assertFalse(transport.resolve(fileRequest()).headers.containsKey("Authorization"))
    }

    @Test
    fun shouldKeepTheRequestsOwnHeaders() = runTest {
        val transport = transportWith(token = null)

        val resolved = transport.resolve(fileRequest().copy(headers = mapOf("Accept" to "audio/mpeg")))

        assertEquals("audio/mpeg", resolved.headers["Accept"])
    }

    @Test
    fun shouldFailWhenTheServiceHasNoBaseUrl() = runTest {
        // A wiring mistake rather than a runtime condition, so it must not answer a half-formed URL
        // that fails later somewhere the cause is invisible.
        val transport =
            KtorClientTransport(
                httpClient = HttpClient(MockEngine { respond("", HttpStatusCode.OK) }),
                baseUrls = emptyMap(),
            )

        val failure = runCatching { transport.resolve(fileRequest()) }.exceptionOrNull()

        assertTrue(failure is KmpClientException, "an unconfigured service must be reported, not guessed")
    }

    // The credential is handed to the client alone, as an application hands it: the transport has no
    // parameter to forget it in.
    private fun transportWith(token: String?, onSend: () -> Unit = {}): KtorClientTransport =
        KtorClientTransport(
            httpClient =
                kmpHttpClient(
                    MockEngine {
                        onSend()
                        respond("", HttpStatusCode.OK)
                    },
                    credentials =
                        token?.let {
                            object : KmpClientCredentials {
                                override suspend fun current(): KmpToken = KmpToken(accessToken = it)
                            }
                        },
                ),
            baseUrls = mapOf(SERVICE to BASE_URL),
        )

    private fun fileRequest(): KmpClientRequest =
        KmpClientRequest(
            method = KmpHttpMethod.GET,
            service = SERVICE,
            pathTemplate = "/companies/{id}/files/{fileId}",
            pathVariables = mapOf("id" to ID, "fileId" to FILE_ID),
        )

    private companion object {

        private const val SERVICE = "companies"

        private const val BASE_URL = "https://api.example.com"

        private const val ID = "11111111-1111-1111-1111-111111111111"

        private const val FILE_ID = "22222222-2222-2222-2222-222222222222"
    }
}
