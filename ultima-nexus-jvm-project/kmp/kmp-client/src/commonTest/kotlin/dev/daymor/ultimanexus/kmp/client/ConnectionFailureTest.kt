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
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertSame
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest

/**
 * Tests that a failed connection reaches the caller as a classified failure whatever the engine threw.
 *
 * A browser's failed fetch surfaces on Kotlin/Wasm as a JavaScript exception, which is a `Throwable` but not an
 * `Exception`; an `Error` stands in for it here so the same expectation holds on every target.
 */
class ConnectionFailureTest {

    private companion object {

        /** The logical service every request targets. */
        private const val SERVICE = "tracks"
    }

    private class EngineFailure(message: String) : Error(message)

    private fun transport(failure: Throwable): KtorClientTransport =
        KtorClientTransport(
            httpClient = HttpClient(MockEngine { throw failure }),
            baseUrls = mapOf(SERVICE to "https://example.test"),
        )

    private fun request(): KmpClientRequest =
        KmpClientRequest(method = KmpHttpMethod.GET, service = SERVICE, pathTemplate = "/tracks")

    @Test
    fun shouldReportAThrowableThatIsNotAnExceptionAsOffline() = runTest {
        val cause = EngineFailure("Failed to fetch")

        val failure = assertFailsWith<KmpClientException> { transport(cause).send(request()) }

        assertEquals(KmpFailureKind.OFFLINE, failure.failure.kind)
        assertSame(cause, failure.cause)
    }

    @Test
    fun shouldReportAThrowableThatIsNotAnExceptionAsOfflineWhenOpeningAStream() = runTest {
        val failure =
            assertFailsWith<KmpClientException> {
                transport(EngineFailure("Failed to fetch")).sendForStream(request()) {}
            }

        assertEquals(KmpFailureKind.OFFLINE, failure.failure.kind)
    }

    @Test
    fun shouldNeverSwallowACancellation() = runTest {
        assertFailsWith<CancellationException> { transport(CancellationException("cancelled")).send(request()) }
    }
}
