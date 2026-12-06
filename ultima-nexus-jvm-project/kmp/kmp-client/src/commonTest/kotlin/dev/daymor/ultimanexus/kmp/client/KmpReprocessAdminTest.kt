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

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.respondError
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import io.ktor.http.headersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Having the AI redo rows that already have a value, through the application's transport.
 *
 * Every assertion fails against a client that sends the wrong route, drops the explicit flag that lets an owner's
 * removal be redone, or sends that flag where the server has no such mark.
 */
class KmpReprocessAdminTest {

    private companion object {

        /** The logical service every request targets. */
        private const val SERVICE = "api"

        /** The base URL the transport resolves that service to. */
        private const val BASE_URL = "https://example.test"

        /** What the server answers to a request that queued one row. */
        private const val QUEUED =
            """{"reason":"QUEUED","batches":1,"queued":1,"skippedReverted":0,"deferred":0,"nextAfter":null,"resumeAt":null}"""
    }

    private class Sent(var method: HttpMethod? = null, var path: String? = null, var body: String? = null)

    private fun admin(
        sent: Sent,
        status: HttpStatusCode = HttpStatusCode.OK,
        answer: String = QUEUED,
        adminPath: String = KmpReprocessAdmin.DEFAULT_ADMIN_PATH,
    ): KmpReprocessAdmin {
        val engine = MockEngine { call: HttpRequestData ->
            sent.method = call.method
            sent.path = call.url.encodedPath
            sent.body = (call.body as? OutgoingContent.ByteArrayContent)?.bytes()?.decodeToString()
            if (status.value < 400) {
                respond(answer, status, headersOf(HttpHeaders.ContentType, "application/json"))
            } else {
                respondError(status)
            }
        }
        val transport = KtorClientTransport(httpClient = kmpHttpClient(engine), baseUrls = mapOf(SERVICE to BASE_URL))

        return KmpReprocessAdmin(transport, SERVICE, adminPath)
    }

    @Test
    fun shouldPostNamedRowsToTheEnrichmentRouteAndDecodeTheCost() = runTest {
        val sent = Sent()

        val result = admin(sent).reprocessEnrichment("track-tags", KmpReprocessRequest.ofIds(listOf("42")))

        assertEquals(HttpMethod.Post, sent.method)
        assertEquals("/admin/enrichment/track-tags/reprocess", sent.path)
        assertEquals("""{"ids":["42"]}""", sent.body)
        assertEquals(KmpReprocessResult(reason = "QUEUED", batches = 1, queued = 1), result)
    }

    @Test
    fun shouldSendTheExplicitFlagOnlyWhenAskedAndAPageWithItsCursor() = runTest {
        val sent = Sent()

        admin(sent).reprocessEnrichment("track-tags", KmpReprocessRequest.all(after = "9001", includeReverted = true))

        assertEquals(
            mapOf("all" to "true", "after" to "9001", "includeReverted" to "true"),
            fieldsOf(checkNotNull(sent.body)),
        )
    }

    @Test
    fun shouldPostToTheEmbeddingRouteWithoutTheRevertedFlag() = runTest {
        val sent = Sent()

        admin(sent, adminPath = "/api/admin")
            .reprocessEmbedding("tracks", KmpReprocessRequest.ofIds(listOf("42"), includeReverted = true))

        assertEquals("/api/admin/embeddings/tracks/reprocess", sent.path)
        assertEquals("""{"ids":["42"]}""", sent.body)
    }

    @Test
    fun shouldDecodeAnAnswerWithTheCursorAndWhenTheQuotaOpens() = runTest {
        val answer =
            """{"reason":"QUOTA_EXHAUSTED","batches":0,"queued":0,"skippedReverted":1,"deferred":4,""" +
                """"nextAfter":"d","resumeAt":"2026-11-18T00:00:00Z","somethingNew":true}"""

        val result = admin(Sent(), answer = answer).reprocessEnrichment("track-tags", KmpReprocessRequest.all())

        assertEquals("QUOTA_EXHAUSTED", result.reason)
        assertEquals(4, result.deferred)
        assertEquals(1, result.skippedReverted)
        assertEquals("d", result.nextAfter)
        assertEquals("2026-11-18T00:00:00Z", result.resumeAt)
    }

    @Test
    fun shouldThrowTheTransportsFailureWhenTheCallerIsNotTheOperator() = runTest {
        val denied = admin(Sent(), status = HttpStatusCode.Forbidden)

        assertFailsWith<KmpClientException> { denied.reprocessEnrichment("track-tags", KmpReprocessRequest.all()) }
    }

    @Test
    fun shouldRefuseARequestThatDoesNotNameTheRowsInExactlyOneWay() {
        assertFailsWith<IllegalArgumentException> { KmpReprocessRequest(ids = listOf("1"), all = true) }
        assertFailsWith<IllegalArgumentException> { KmpReprocessRequest() }
        assertFailsWith<IllegalArgumentException> { KmpReprocessRequest(ids = listOf("1"), after = "1") }
        assertNull(KmpReprocessRequest.all().after)
    }

    private fun fieldsOf(text: String): Map<String, String> =
        Json.parseToJsonElement(text).jsonObject.mapValues { (_, value) -> value.jsonPrimitive.content }
}
