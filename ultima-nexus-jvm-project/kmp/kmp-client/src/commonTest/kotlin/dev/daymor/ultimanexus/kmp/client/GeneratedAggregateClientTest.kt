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

import dev.daymor.ultimanexus.kmp.client.generated.PlayAggregateField
import dev.daymor.ultimanexus.kmp.client.generated.PlayClient
import dev.daymor.ultimanexus.kmp.client.generated.PlayGroupField
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

/**
 * Proves the aggregate operation the multiplatform client generator emits compiles against this runtime, puts the
 * request on the wire the server binds, and reads the rows back by the projections that asked for them.
 *
 * The client under test is a checked-in copy of real generator output, pinned to the generator by
 * KmpAggregateFixtureDriftTest.
 */
class GeneratedAggregateClientTest {

    private companion object {

        private const val SERVICE = "plays"

        private const val BASE_URL = "https://api.example.test"

        private const val ROWS =
            """[{"track":"so-what","count":2,"lastPlayed":1760000000000},{"track":"blue","count":1}]"""
    }

    private val plays = KmpAggregateProjection.count()

    private val lastPlayed = KmpAggregateProjection.max(PlayAggregateField.PLAYED_AT, alias = "lastPlayed")

    private fun client(
        status: HttpStatusCode = HttpStatusCode.OK,
        body: String = ROWS,
        sent: MutableList<HttpRequestData> = mutableListOf(),
    ): PlayClient =
        PlayClient(
            KtorClientTransport(
                HttpClient(
                    MockEngine { request ->
                        sent.add(request)
                        respond(body, status, headersOf(HttpHeaders.ContentType, "application/json"))
                    }
                ),
                mapOf(SERVICE to BASE_URL),
            )
        )

    @Test
    fun shouldSendTheProjectionsGroupsAndFiltersToTheAggregateRoute() = runTest {
        val sent = mutableListOf<HttpRequestData>()

        client(sent = sent).aggregate(listOf(plays, lastPlayed), listOf(PlayGroupField.TRACK), trackEq = "so-what")

        val request = sent.single()
        assertEquals("/plays/aggregate", request.url.encodedPath)
        assertEquals(listOf("count()", "lastPlayed:playedAt.max()"), request.url.parameters.getAll("aggregate"))
        assertEquals(listOf("track"), request.url.parameters.getAll("groupBy"))
        assertEquals("so-what", request.url.parameters["trackEq"])
    }

    @Test
    fun shouldReadEachRowByTheProjectionsThatAskedForIt() = runTest {
        val rows = client().aggregate(listOf(plays, lastPlayed), listOf(PlayGroupField.TRACK))

        assertEquals(listOf("so-what", "blue"), rows.map { it.group(PlayGroupField.TRACK) })
        assertEquals(listOf(2L, 1L), rows.map { it.long(plays) })
        assertEquals(listOf(1_760_000_000_000L, null), rows.map { it.long(lastPlayed) })
    }

    @Test
    fun shouldAnswerNoRowWhenNothingMatched() = runTest {
        assertTrue(client(body = "[]").aggregate(listOf(plays)).isEmpty())
    }

    @Test
    fun shouldFailAsOfflineWithoutANetworkBecauseAnAggregateIsNeverCached() = runTest {
        val offline =
            PlayClient(
                KtorClientTransport(
                    HttpClient(MockEngine { throw Error("Failed to fetch") }),
                    mapOf(SERVICE to BASE_URL),
                )
            )

        val failure = assertFailsWith<KmpClientException> { offline.aggregate(listOf(plays)) }

        assertEquals(KmpFailureKind.OFFLINE, failure.failure.kind)
    }

    @Test
    fun shouldReportARefusedRequestAsInvalid() = runTest {
        val failure =
            assertFailsWith<KmpClientException> {
                client(status = HttpStatusCode.BadRequest, body = """{"detail":"groupBy field is not groupable"}""")
                    .aggregate(listOf(plays))
            }

        assertEquals(KmpFailureKind.INVALID, failure.failure.kind)
    }
}
