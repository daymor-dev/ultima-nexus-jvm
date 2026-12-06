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
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

/** Tests that a binary body streams through the transport without being collected into memory first. */
class StreamingDownloadTest {

    private companion object {

        /** The logical service the request targets. */
        private const val SERVICE = "tracks"

        /** The base URL the transport resolves that service to. */
        private const val BASE_URL = "https://example.test"

        /** The body every streamed response carries. */
        private val PAYLOAD = ByteArray(200_000) { (it % 251).toByte() }
    }

    private fun transportReturning(body: ByteArray, contentType: String = "audio/flac"): KtorClientTransport =
        KtorClientTransport(
            httpClient =
                HttpClient(
                    MockEngine { _ ->
                        respond(
                            content = body,
                            status = HttpStatusCode.OK,
                            headers =
                                headersOf(
                                    HttpHeaders.ContentType to listOf(contentType),
                                    HttpHeaders.ContentLength to listOf(body.size.toString()),
                                ),
                        )
                    }
                ),
            baseUrls = mapOf(SERVICE to BASE_URL),
        )

    private fun request(): KmpClientRequest =
        KmpClientRequest(method = KmpHttpMethod.GET, service = SERVICE, pathTemplate = "/tracks/1/audio")

    @Test
    fun shouldStreamWholeBodyWhenReadInChunks() = runTest {
        val received =
            transportReturning(PAYLOAD).sendForStream(request()) { stream ->
                val collected = mutableListOf<Byte>()
                stream.consumeEachChunk { buffer, read ->
                    for (index in 0 until read) {
                        collected += buffer[index]
                    }
                }
                collected.toByteArray()
            }

        assertContentEquals(PAYLOAD, received)
    }

    @Test
    fun shouldReportContentLengthAndTypeWhenServerDeclaresThem() = runTest {
        val metadata =
            transportReturning(PAYLOAD).sendForStream(request()) { stream ->
                stream.contentLength to stream.contentType
            }

        assertEquals(PAYLOAD.size.toLong(), metadata.first)
        assertTrue(metadata.second?.startsWith("audio/flac") == true)
    }

    @Test
    fun shouldReadBodyInSeveralChunksRatherThanOne() = runTest {
        val chunkCount =
            transportReturning(PAYLOAD).sendForStream(request()) { stream ->
                var chunks = 0
                stream.consumeEachChunk(bufferSize = 8_192) { _, _ -> chunks++ }
                chunks
            }

        assertTrue(chunkCount > 1, "a 200 KB body read in 8 KB chunks should take several reads, took $chunkCount")
    }

    @Test
    fun shouldReturnWhateverTheBlockProduced() = runTest {
        val total =
            transportReturning(PAYLOAD).sendForStream(request()) { stream -> stream.consumeEachChunk { _, _ -> } }

        assertEquals(PAYLOAD.size.toLong(), total)
    }

    @Test
    fun shouldCollectSmallBodyWhenCallerAsksForAllBytes() = runTest {
        val small = ByteArray(64) { it.toByte() }

        val received = transportReturning(small).sendForStream(request()) { stream -> stream.readAllBytes() }

        assertContentEquals(small, received)
    }

    @Test
    fun shouldFailWithoutRunningBlockWhenServerRejectsTheRequest() = runTest {
        val transport =
            KtorClientTransport(
                httpClient = HttpClient(MockEngine { _ -> respondError(HttpStatusCode.NotFound) }),
                baseUrls = mapOf(SERVICE to BASE_URL),
            )
        var ran = false

        assertFailsWith<KmpClientException> { transport.sendForStream(request()) { ran = true } }

        assertTrue(!ran, "the consumer block must not run for a failed response")
    }
}
