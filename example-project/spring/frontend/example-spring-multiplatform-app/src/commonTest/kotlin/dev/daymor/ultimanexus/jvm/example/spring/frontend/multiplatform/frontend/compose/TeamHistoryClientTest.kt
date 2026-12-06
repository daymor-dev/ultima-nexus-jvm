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

package dev.daymor.ultimanexus.jvm.example.spring.frontend.multiplatform.frontend.compose

import dev.daymor.ultimanexus.jvm.example.spring.frontend.multiplatform.client.kmp.TeamClient
import dev.daymor.ultimanexus.jvm.example.spring.frontend.multiplatform.dto.TeamResponse
import dev.daymor.ultimanexus.kmp.client.KmpClientException
import dev.daymor.ultimanexus.kmp.client.KtorClientTransport
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonPrimitive

/**
 * Drives the generated team client's audit-trail calls against the routes the server's `@History` publishes: the trail,
 * one revision, and restoring a revision, which answers the team as it is after the restore.
 */
class TeamHistoryClientTest {

    private val seen = mutableListOf<HttpRequestData>()

    private fun client(answer: MockRequestHandleScope.(HttpRequestData) -> HttpResponseData): TeamClient =
        TeamClient(
            KtorClientTransport(
                HttpClient(
                    MockEngine { request ->
                        seen += request
                        answer(request)
                    }
                ),
                baseUrls = AppServices.baseUrls("https://example.test/api"),
            )
        )

    private fun MockRequestHandleScope.json(body: String, status: HttpStatusCode = HttpStatusCode.OK) =
        respond(
            content = body,
            status = status,
            headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
        )

    @Test
    fun readsTheTrailNewestFirstWithTheRecordedValues() = runTest {
        val trail =
            """[{"entityType":"Team","entityId":"7","revision":2,"kind":"UPDATED","changedBy":"alice",""" +
                """"changedAt":"2026-11-13T10:00:00Z","state":{"name":"field-ops"}},""" +
                """{"entityType":"Team","entityId":"7","revision":1,"kind":"CREATED",""" +
                """"changedAt":"2026-11-12T10:00:00Z","state":{"name":"field-support"}}]"""

        val revisions = client { json(trail) }.history("7", page = 1, size = 20)

        assertEquals(listOf(2L, 1L), revisions.map { it.revision })
        assertEquals(JsonPrimitive("field-support"), revisions.last().state["name"])
        assertEquals("/api/teams/7/history", seen.single().url.encodedPath)
        assertEquals("page=1&size=20", seen.single().url.encodedQuery)
    }

    @Test
    fun readsOneRevision() = runTest {
        val revision =
            client {
                    json(
                        """{"entityType":"Team","entityId":"7","revision":1,"kind":"CREATED",""" +
                            """"changedAt":"2026-11-12T10:00:00Z","state":{"name":"field-support"}}"""
                    )
                }
                .historyAt("7", 1)

        assertNotNull(revision)
        assertEquals("CREATED", revision.kind)
        assertEquals("/api/teams/7/history/1", seen.single().url.encodedPath)
    }

    @Test
    fun restoresARevisionAndAnswersTheRestoredTeam() = runTest {
        val restored = client { json("""{"id":"7","name":"field-support"}""") }.restoreRevision("7", 1)

        assertEquals(TeamResponse(id = "7", name = "field-support"), restored)
        assertEquals(HttpMethod.Post, seen.single().method)
        assertEquals("/api/teams/7/history/1/restore", seen.single().url.encodedPath)
    }

    @Test
    fun surfacesTheRefusalOfARevisionThatRecordsADelete() = runTest {
        val refusal =
            assertFailsWith<KmpClientException> {
                client {
                        json(
                            """{"status":400,"detail":"Revision 3 records a delete, so it holds no state to restore"}""",
                            HttpStatusCode.BadRequest,
                        )
                    }
                    .restoreRevision("7", 3)
            }

        assertEquals(400, refusal.status)
    }
}
