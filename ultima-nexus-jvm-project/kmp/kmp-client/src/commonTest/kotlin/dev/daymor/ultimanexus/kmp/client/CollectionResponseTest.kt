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
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.Serializable

/**
 * Tests that a generated client reads a collection from the shape the framework's own REST layer actually sends.
 *
 * A collection endpoint answers with a page envelope, not a bare array. Decoding only the array makes `findAll` fail
 * for every entity on every target, which no test covered because none had run against a real backend.
 */
class CollectionResponseTest {

    @Serializable data class Track(val id: String, val title: String)

    private companion object {

        /** The logical service every request targets. */
        private const val SERVICE = "tracks"

        /** The base URL the transport resolves that service to. */
        private const val BASE_URL = "https://example.test"

        /** What the framework's REST layer answers a collection request with. */
        private val PAGE_BODY =
            """
            {"content":[{"id":"1","title":"Kind of Blue"},{"id":"2","title":"All Blues"}],
             "pageRequest":{"page":1,"size":20,"requestTotal":false},"totalElementsOrNull":null}
            """
                .trimIndent()

        /** What the REST layer answers with when the request asked for the total (`total=true`). */
        private val COUNTED_PAGE_BODY =
            """
            {"content":[{"id":"1","title":"Kind of Blue"}],
             "pageRequest":{"page":1,"size":1,"requestTotal":true},"totalElementsOrNull":42}
            """
                .trimIndent()

        /** What an unpaginated endpoint answers with. */
        private val ARRAY_BODY = """[{"id":"1","title":"Kind of Blue"}]"""
    }

    private fun transportReturning(body: String): KtorClientTransport =
        KtorClientTransport(
            httpClient =
                HttpClient(
                    MockEngine {
                        respond(
                            content = body,
                            status = HttpStatusCode.OK,
                            headers = headersOf(HttpHeaders.ContentType, "application/json"),
                        )
                    }
                ),
            baseUrls = mapOf(SERVICE to BASE_URL),
        )

    private fun request(): KmpClientRequest =
        KmpClientRequest(method = KmpHttpMethod.GET, service = SERVICE, pathTemplate = "/tracks")

    @Test
    fun shouldReadTheRowsOutOfThePageTheRestLayerSends() = runTest {
        val tracks = transportReturning(PAGE_BODY).sendForList<Track>(request())

        assertEquals(listOf("Kind of Blue", "All Blues"), tracks.map(Track::title))
    }

    @Test
    fun shouldStillReadAPlainArrayWhenTheEndpointIsNotPaginated() = runTest {
        val tracks = transportReturning(ARRAY_BODY).sendForList<Track>(request())

        assertEquals(listOf("Kind of Blue"), tracks.map(Track::title))
    }

    @Test
    fun shouldReadAnEmptyPageWhenTheServerOmitsTheContentKey() = runTest {
        val tracks = transportReturning("""{"pageRequest":{"page":1,"size":20}}""").sendForList<Track>(request())

        assertTrue(tracks.isEmpty())
    }

    @Test
    fun shouldReadTheTotalWhenTheServerCountedTheMatchingRows() = runTest {
        val page = transportReturning(COUNTED_PAGE_BODY).sendForPage<Track>(request())

        assertEquals(listOf("Kind of Blue"), page.content.map(Track::title))
        assertEquals(42L, page.totalElements)
    }

    @Test
    fun shouldReportNoTotalWhenTheServerDidNotCount() = runTest {
        val page = transportReturning(PAGE_BODY).sendForPage<Track>(request())

        assertEquals(2, page.content.size)
        assertNull(page.totalElements)
    }

    @Test
    fun shouldReportNoTotalWhenTheEndpointAnswersAPlainArray() = runTest {
        val page = transportReturning(ARRAY_BODY).sendForPage<Track>(request())

        assertEquals(1, page.content.size)
        assertNull(page.totalElements)
    }
}
