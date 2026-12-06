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

package dev.daymor.ultimanexus.jvm.example.spring.frontend.multiplatform.frontend.compose

import dev.daymor.ultimanexus.jvm.example.spring.frontend.multiplatform.client.kmp.PlayEventAggregateField
import dev.daymor.ultimanexus.jvm.example.spring.frontend.multiplatform.client.kmp.PlayEventClient
import dev.daymor.ultimanexus.jvm.example.spring.frontend.multiplatform.client.kmp.PlayEventGroupField
import dev.daymor.ultimanexus.kmp.client.KmpAggregateProjection
import dev.daymor.ultimanexus.kmp.client.KmpClientException
import dev.daymor.ultimanexus.kmp.client.KmpFailureKind
import dev.daymor.ultimanexus.kmp.client.KtorClientTransport
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.headersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlinx.coroutines.test.runTest

/**
 * Drives the generated play-event client's aggregate: the plays and the latest play per track, read in one request from
 * `GET /play-events/aggregate` and back by the same typed projections that asked for them.
 */
class PlayEventTotalsClientTest {

    private val plays = KmpAggregateProjection.count()

    private val lastPlayed = KmpAggregateProjection.max(PlayEventAggregateField.PLAYED_AT)

    private fun client(sent: MutableList<HttpRequestData> = mutableListOf(), body: String = ROWS): PlayEventClient =
        PlayEventClient(
            KtorClientTransport(
                HttpClient(
                    MockEngine { request ->
                        sent.add(request)
                        respond(
                            content = body,
                            headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
                        )
                    }
                ),
                baseUrls = mapOf(PlayEventClient.SERVICE to "https://example.test/api"),
            )
        )

    @Test
    fun asksForThePlaysAndTheLatestPlayPerTrackInOneRequest() = runTest {
        val sent = mutableListOf<HttpRequestData>()

        client(sent).aggregate(listOf(plays, lastPlayed), groupBy = listOf(PlayEventGroupField.TRACK))

        val request = sent.single()
        assertEquals("/api/play-events/aggregate", request.url.encodedPath)
        assertEquals(listOf("count()", "playedAt.max()"), request.url.parameters.getAll("aggregate"))
        assertEquals(listOf("track"), request.url.parameters.getAll("groupBy"))
    }

    @Test
    fun readsEachTrackTotalByTheProjectionsThatAskedForIt() = runTest {
        val rows = client().aggregate(listOf(plays, lastPlayed), groupBy = listOf(PlayEventGroupField.TRACK))

        assertEquals(
            listOf(Triple("so-what", 2L, 1_760_000_000_000L), Triple("blue-in-green", 1L, 1_750_000_000_000L)),
            rows.map { Triple(it.group(PlayEventGroupField.TRACK), it.long(plays), it.long(lastPlayed)) },
        )
    }

    @Test
    fun failsAsOfflineWithoutANetworkBecauseTotalsAreNeverCached() = runTest {
        val offline =
            PlayEventClient(
                KtorClientTransport(
                    HttpClient(MockEngine { throw Error("Failed to fetch") }),
                    baseUrls = mapOf(PlayEventClient.SERVICE to "https://example.test/api"),
                )
            )

        val failure = assertFailsWith<KmpClientException> { offline.aggregate(listOf(plays)) }

        assertEquals(KmpFailureKind.OFFLINE, failure.failure.kind)
    }

    private companion object {

        private const val ROWS =
            """[{"track":"so-what","count":2,"playedAt_max":1760000000000},""" +
                """{"track":"blue-in-green","count":1,"playedAt_max":1750000000000}]"""
    }
}
