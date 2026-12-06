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

import dev.daymor.ultimanexus.jvm.example.spring.frontend.multiplatform.Severity
import dev.daymor.ultimanexus.jvm.example.spring.frontend.multiplatform.TicketSummary
import dev.daymor.ultimanexus.jvm.example.spring.frontend.multiplatform.client.kmp.TicketClient
import dev.daymor.ultimanexus.kmp.client.KtorClientTransport
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.headersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.test.runTest

/**
 * Drives the generated ticket client's named-projection methods: the client decodes the answer into [TicketSummary],
 * the Kotlin peer the processor writes for the server's projection record, because the server type is a Java record of
 * a module this client never compiles against.
 */
class TicketProjectionClientTest {

    private fun client(body: String): TicketClient =
        TicketClient(
            KtorClientTransport(
                HttpClient(
                    MockEngine {
                        respond(
                            content = body,
                            headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
                        )
                    }
                ),
                baseUrls = AppServices.baseUrls("https://example.test/api"),
            )
        )

    @Test
    fun decodesAPageOfTheProjectionIntoTheClientSidePeer() = runTest {
        val page =
            """{"content":[{"id":"1","title":"Printer jam","severity":"MAJOR"},{"id":"2","title":"Down","severity":"CRITICAL"}]}"""

        val summaries = client(page).findAllTicketSummary()

        assertEquals(
            listOf(TicketSummary("1", "Printer jam", Severity.MAJOR), TicketSummary("2", "Down", Severity.CRITICAL)),
            summaries,
        )
    }

    @Test
    fun decodesOneProjectionAndLeavesAnAbsentFieldNull() = runTest {
        val summary = client("""{"id":"1","title":"Printer jam"}""").findTicketSummaryById("1")

        assertEquals(TicketSummary("1", "Printer jam", null), summary)
    }
}
