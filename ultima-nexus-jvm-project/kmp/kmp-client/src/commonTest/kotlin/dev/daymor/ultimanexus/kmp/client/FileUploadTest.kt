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
import io.ktor.http.content.OutgoingContent
import io.ktor.utils.io.ByteChannel
import io.ktor.utils.io.readRemaining
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import kotlinx.io.Buffer
import kotlinx.io.buffered
import kotlinx.io.readByteArray
import kotlinx.io.write

/**
 * Tests that a generated client can send a file to the file sub-resource its own server generates.
 *
 * The upload is the half of the attachment surface that had no client spelling at all: the endpoint was generated and
 * nothing could reach it.
 */
class FileUploadTest {

    private companion object {

        /** The logical service every request targets. */
        private const val SERVICE = "tracks"

        /** The base URL the transport resolves that service to. */
        private const val BASE_URL = "https://example.test"

        /** The content the upload carries. */
        private val CONTENT = "ID3audio-bytes".encodeToByteArray()
    }

    private fun upload(): KmpFileUpload = KmpFileUpload.ofBytes("so-what.mp3", "audio/mpeg", CONTENT)

    private fun uploadRequest(): KmpClientRequest =
        KmpClientRequest(
            method = KmpHttpMethod.POST,
            service = SERVICE,
            pathTemplate = "/tracks/{id}/files",
            pathVariables = mapOf("id" to "1"),
            file = upload(),
        )

    private fun transport(engine: MockEngine): KtorClientTransport =
        KtorClientTransport(httpClient = HttpClient(engine), baseUrls = mapOf(SERVICE to BASE_URL))

    @Test
    fun shouldSendTheFileAsTheMultipartPartTheServerBinds() = runTest {
        var captured = ""
        val engine = MockEngine { call ->
            val channel = ByteChannel(autoFlush = true)
            (call.body as OutgoingContent.WriteChannelContent).writeTo(channel)
            channel.flushAndClose()
            captured = channel.readRemaining().readByteArray().decodeToString()
            respond(content = "", status = HttpStatusCode.Created)
        }

        transport(engine).send(uploadRequest())

        assertTrue(captured.contains("name=\"file\""), "the generated controller binds a part named 'file'")
        assertTrue(captured.contains("filename=\"so-what.mp3\""), "the filename must reach the server")
        assertTrue(captured.contains("audio/mpeg"), "the content type must reach the server")
        assertTrue(captured.contains("audio-bytes"), "the content itself must travel")
    }

    @Test
    fun shouldSendMultipartRatherThanJsonWhenTheRequestCarriesAFile() = runTest {
        var contentType = ""
        val engine = MockEngine { call ->
            contentType = call.body.contentType?.toString().orEmpty()
            respond(content = "", status = HttpStatusCode.Created)
        }

        transport(engine).send(uploadRequest())

        assertTrue(contentType.startsWith("multipart/form-data"), contentType)
    }

    @Test
    fun shouldStillSendJsonWhenTheRequestCarriesNoFile() = runTest {
        var contentType = ""
        val engine = MockEngine { call ->
            contentType = call.body.contentType?.toString().orEmpty()
            respond(content = "", status = HttpStatusCode.Created)
        }

        transport(engine)
            .send(
                KmpClientRequest(method = KmpHttpMethod.POST, service = SERVICE, pathTemplate = "/tracks", body = "{}")
            )

        assertEquals("application/json", contentType)
    }

    @Test
    fun shouldReadALazyUploadOnlyWhenTheRequestIsSent() = runTest {
        var opened = 0
        val lazy =
            KmpFileUpload.lazy("so-what.mp3", "audio/mpeg", CONTENT.size.toLong()) {
                opened++
                yield()
                Buffer().apply { write(CONTENT) }
            }
        var captured = ""
        val engine = MockEngine { call ->
            val channel = ByteChannel(autoFlush = true)
            (call.body as OutgoingContent.WriteChannelContent).writeTo(channel)
            channel.flushAndClose()
            captured = channel.readRemaining().readByteArray().decodeToString()
            respond(content = "", status = HttpStatusCode.Created)
        }

        assertEquals(0, opened, "building the upload must not read it")

        transport(engine)
            .send(
                KmpClientRequest(
                    method = KmpHttpMethod.POST,
                    service = SERVICE,
                    pathTemplate = "/tracks/{id}/files",
                    pathVariables = mapOf("id" to "1"),
                    file = lazy,
                )
            )

        assertEquals(1, opened)
        assertTrue(captured.contains("audio-bytes"), "the lazily opened content must travel")
    }

    @Test
    fun shouldAnnounceTheLengthOfALazyUploadBeforeReadingIt() = runTest {
        var announced: Long? = null
        val engine = MockEngine { call ->
            announced = call.body.contentLength
            respond(content = "", status = HttpStatusCode.Created)
        }
        val lazy =
            KmpFileUpload.lazy("a.mp3", "audio/mpeg", CONTENT.size.toLong()) { Buffer().apply { write(CONTENT) } }

        transport(engine)
            .send(KmpClientRequest(method = KmpHttpMethod.POST, service = SERVICE, pathTemplate = "/f", file = lazy))

        assertTrue((announced ?: 0) > CONTENT.size, "the multipart framing is counted around the content: $announced")
    }

    @Test
    fun shouldOpenAFreshSourceOnEveryOpen() = runTest {
        val upload = upload()

        assertEquals(CONTENT.decodeToString(), upload.open().buffered().readByteArray().decodeToString())
        assertEquals(CONTENT.decodeToString(), upload.open().buffered().readByteArray().decodeToString())
    }

    @Test
    fun shouldKeepTheLazySourceWhenTheMediaTypeChanges() = runTest {
        val retyped =
            KmpFileUpload.lazy("a", "application/octet-stream") { Buffer().apply { write(CONTENT) } }
                .withContentType("audio/mpeg")

        assertEquals("audio/mpeg", retyped.contentType)
        assertEquals(CONTENT.decodeToString(), retyped.open().buffered().readByteArray().decodeToString())
    }
}
