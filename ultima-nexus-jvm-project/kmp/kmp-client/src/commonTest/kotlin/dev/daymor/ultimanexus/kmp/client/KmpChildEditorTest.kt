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

import dev.daymor.ultimanexus.kmp.client.generated.ShelfClient
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlinx.coroutines.test.runTest

/**
 * Tests that the editor the server answers with decodes, and that the rows a client sends back are the ones the server
 * binds.
 *
 * The server answers with the whole editor and takes a bare list of rows, so the two directions are different shapes
 * and each is pinned against the wire text the server produces and expects.
 */
class KmpChildEditorTest {

    private companion object {

        /** The logical service every request targets. */
        private const val SERVICE = "shelves"

        /** What the server answers an editor read with. */
        private const val EDITOR =
            """{"name":"entries","label":"Entries","fields":[{"name":"text","label":"Text","required":true}],""" +
                """"rows":[{"id":"a1","values":{"text":"Arrived"}},{"id":"b2","values":{"text":"Left"}}]}"""
    }

    private fun transport(
        record: MutableList<String>,
        bodies: MutableList<String> = mutableListOf(),
    ): KmpClientTransport {
        val engine = MockEngine { request ->
            record.add(request.method.value + " " + request.url.encodedPath)
            bodies.add((request.body as? TextContent)?.text.orEmpty())
            respond(EDITOR, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
        }

        return KtorClientTransport(HttpClient(engine), mapOf(SERVICE to "https://api.example.test"))
    }

    @Test
    fun shouldDecodeTheEditorTheServerAnswers() = runTest {
        val request =
            KmpClientRequest(
                method = KmpHttpMethod.GET,
                service = SERVICE,
                pathTemplate = "/journals/{id}/entries-editor",
                pathVariables = mapOf("id" to "j1"),
            )

        val editor = transport(mutableListOf()).sendForObject<KmpChildEditor>(request)

        assertEquals("Entries", editor?.label)
        assertEquals(listOf(KmpChildField("text", "Text", true)), editor?.fields)
        assertEquals(listOf("Arrived", "Left"), editor?.rows?.map { it.values.getValue("text") })
        assertEquals(listOf("a1", "b2"), editor?.rows?.map { it.id })
    }

    @Test
    fun shouldReadTheEditorThroughTheGeneratedClientFromTheParentsPath() = runTest {
        val calls = mutableListOf<String>()

        val editor = ShelfClient(transport(calls)).readBooksEditor("s1")

        assertEquals(listOf("GET /shelves/s1/books-editor"), calls)
        assertEquals(2, editor?.rows?.size)
    }

    @Test
    fun shouldReplaceTheListThroughTheGeneratedClientWithTheRowsAsTheBody() = runTest {
        val calls = mutableListOf<String>()
        val bodies = mutableListOf<String>()
        val rows = listOf(KmpChildRow(null, mapOf("text" to "New")))

        val editor = ShelfClient(transport(calls, bodies)).replaceBooksEditor("s1", rows)

        assertEquals(listOf("PUT /shelves/s1/books-editor"), calls)
        assertEquals(listOf("""[{"values":{"text":"New"}}]"""), bodies)
        assertEquals("Entries", editor?.label)
    }

    @Test
    fun shouldRaiseTheRefusalWhenTheServerRefusesTheListBecauseOfTheChildsRoles() = runTest {
        val calls = mutableListOf<String>()
        val engine = MockEngine { request ->
            calls.add(request.method.value + " " + request.url.encodedPath)
            respond("", HttpStatusCode.Forbidden, headersOf(HttpHeaders.ContentType, "application/problem+json"))
        }
        val client = ShelfClient(KtorClientTransport(HttpClient(engine), mapOf(SERVICE to "https://api.example.test")))

        val refused =
            assertFailsWith<KmpClientException> {
                client.replaceBooksEditor("s1", listOf(KmpChildRow(null, mapOf("text" to "New"))))
            }

        assertEquals(listOf("PUT /shelves/s1/books-editor"), calls)
        assertEquals(KmpFailureKind.FORBIDDEN, refused.failure.kind)
    }

    @Test
    fun shouldSendAddedRowsWithNoIdentifierAndStoredRowsWithTheirs() {
        val body =
            encodedBody(
                listOf(KmpChildRow("a1", mapOf("text" to "Arrived")), KmpChildRow(null, mapOf("text" to "New")))
            )

        assertEquals("""[{"id":"a1","values":{"text":"Arrived"}},{"values":{"text":"New"}}]""", body)
    }

    @Test
    fun shouldReadARowTheServerSentWithoutAnIdentifierAsNotStored() {
        val row = KmpJson.decodeFromString<KmpChildRow>("""{"values":{"text":"New"}}""")

        assertNull(row.id)
        assertFalse(row.values.isEmpty())
    }
}
