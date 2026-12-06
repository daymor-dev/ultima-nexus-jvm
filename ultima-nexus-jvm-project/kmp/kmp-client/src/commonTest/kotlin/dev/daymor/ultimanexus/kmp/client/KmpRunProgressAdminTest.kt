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
import io.ktor.http.headersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

/**
 * Following a run: the wire types, the route of each kind and the schedule calls, through the application's transport.
 *
 * Every assertion fails against a client that reads the wrong route group, drops the run reference, or treats a state a
 * newer server adds as an error.
 */
class KmpRunProgressAdminTest {

    private companion object {

        private const val SERVICE = "api"
        private const val BASE_URL = "https://example.test"

        /** A run that is going on, as the follow routes answer it. */
        const val RUNNING =
            """{"run":{"id":"abc","kind":"ENRICHMENT","name":"track-tags"},"state":"RUNNING",
            "messageKey":"ultima-nexus.run.state.running","batches":{"planned":4,"done":1,"failed":0},
            "rows":{"planned":100,"done":25,"failed":0},
            "timing":{"startedAt":"2026-11-18T10:00:00Z","finishedAt":null,"elapsedMillis":8200},"detail":null,
            "follows":null}"""

        /** A batch waiting for its retry after a provider outage, then the batch given up. */
        const val RETRYING =
            """{"run":{"id":"abc","kind":"ENRICHMENT","name":"track-tags"},"state":"RUNNING",
            "messageKey":"ultima-nexus.run.state.running","batches":{"planned":2,"done":1,"failed":0},
            "rows":{"planned":50,"done":25,"failed":0},
            "timing":{"startedAt":"2026-11-18T10:00:00Z","finishedAt":null,"elapsedMillis":8200},"detail":null,
            "follows":null,"attempts":{"highest":2,"retrying":1,"nextRetryAt":"2026-11-18T10:05:00Z",
            "failure":{"messageKey":"ultima-nexus.run.failure.ai-provider-unavailable","message":"The AI provider is busy."}}}"""

        /** A finished schedule run with what it reported. */
        const val FINISHED =
            """{"run":{"id":"s1","kind":"SCHEDULE","name":"nightly"},"state":"DONE",
            "messageKey":"ultima-nexus.run.state.done","batches":{"planned":0,"done":0,"failed":0},
            "rows":{"planned":0,"done":0,"failed":0},
            "timing":{"startedAt":"2026-11-18T10:00:00Z","finishedAt":"2026-11-18T10:00:01Z","elapsedMillis":1000},
            "detail":{"reason":"QUOTA_EXHAUSTED","messageKey":"ultima-nexus.schedule.run.quota-exhausted",
            "counts":{"batches":2,"queued":40},"resumeAt":"2026-11-18T12:00:00Z"},
            "follows":{"id":"e1","kind":"ENRICHMENT","name":"track-tags"}}"""
    }

    private class Sent(var method: HttpMethod? = null, var path: String? = null)

    private fun transport(sent: Sent, answer: String, status: HttpStatusCode = HttpStatusCode.OK): KtorClientTransport {
        val engine = MockEngine { call: HttpRequestData ->
            sent.method = call.method
            sent.path = call.url.encodedPath
            if (status.value < 400) {
                respond(answer, status, headersOf(HttpHeaders.ContentType, "application/json"))
            } else {
                respondError(status)
            }
        }
        return KtorClientTransport(httpClient = kmpHttpClient(engine), baseUrls = mapOf(SERVICE to BASE_URL))
    }

    @Test
    fun shouldDecodeARunThatGoesOnWithItsCountsAndTiming() = runTest {
        val sent = Sent()

        val report =
            KmpRunProgressAdmin(transport(sent, RUNNING), SERVICE).read(KmpRunRef("abc", "ENRICHMENT", "track-tags"))

        assertEquals(HttpMethod.Get, sent.method)
        assertEquals("/admin/enrichment/track-tags/runs/abc", sent.path)
        assertEquals(KmpRunState.RUNNING, report.state)
        assertEquals(KmpRunCount(4, 1, 0), report.batches)
        assertEquals(3, report.batches.remaining)
        assertEquals(25, report.rows.done)
        assertNull(report.timing.finishedAt)
        assertEquals(8200L, report.timing.elapsedMillis)
        assertNull(report.detail)
        assertFalse(report.isTerminal)
        assertEquals(0.25f, report.batches.fractionEnded())
    }

    @Test
    fun shouldDecodeTheRetryAndItsReasonAndKeepARunThatWaitsToRetryActive() = runTest {
        val report =
            KmpRunProgressAdmin(transport(Sent(), RETRYING), SERVICE).read(KmpRunRef("abc", "ENRICHMENT", "track-tags"))

        assertEquals(KmpRunState.RUNNING, report.state)
        assertFalse(report.isTerminal, "a batch that waits to retry is never done")
        assertTrue(report.attempts.isWaitingToRetry)
        assertEquals(2, report.attempts.highest)
        assertEquals("2026-11-18T10:05:00Z", report.attempts.nextRetryAt)
        assertEquals(
            KmpRunFailure("ultima-nexus.run.failure.ai-provider-unavailable", "The AI provider is busy."),
            report.attempts.failure,
        )
    }

    @Test
    fun shouldDecodeAReportOfAnOlderServerWithNoAttemptsAsNeverFailed() = runTest {
        val report =
            KmpRunProgressAdmin(transport(Sent(), RUNNING), SERVICE).read(KmpRunRef("abc", "ENRICHMENT", "track-tags"))

        assertEquals(KmpRunAttempts(), report.attempts)
        assertFalse(report.attempts.isWaitingToRetry)
        assertNull(report.attempts.failure)
    }

    @Test
    fun shouldDecodeAFinishedScheduleRunWithTheDetailItReported() = runTest {
        val sent = Sent()

        val report =
            KmpRunProgressAdmin(transport(sent, FINISHED), SERVICE, "/api/admin")
                .read(KmpRunRef("s1", "SCHEDULE", "nightly"))

        assertEquals("/api/admin/schedules/nightly/runs/s1", sent.path)
        assertTrue(report.isTerminal)
        assertEquals("QUOTA_EXHAUSTED", assertNotNull(report.detail).reason)
        assertEquals(40L, report.detail?.count("queued"))
        assertEquals(KmpRunRef("e1", "ENRICHMENT", "track-tags"), report.follows)
        assertEquals(1f, KmpRunCount().fractionEnded(), "nothing planned counts as ended")
    }

    @Test
    fun shouldFollowEmbeddingRunsOnTheEmbeddingsGroupAndRefuseAKindItDoesNotKnow() = runTest {
        val sent = Sent()
        val admin = KmpRunProgressAdmin(transport(sent, RUNNING), SERVICE)

        admin.read(KmpRunRef("x", "EMBEDDING", "docs"))
        assertEquals("/admin/embeddings/docs/runs/x", sent.path)

        assertFailsWith<IllegalArgumentException> { admin.read(KmpRunRef("x", "OTHER", "docs")) }
    }

    @Test
    fun shouldTreatAStateANewerServerAddsAsActiveAndKnowTheThreeEndingStates() {
        assertTrue(KmpRunState.isActive("PAUSED_BY_OPERATOR"))
        listOf("DONE", "FAILED", "NOT_NEEDED").forEach { assertTrue(KmpRunState.isTerminal(it), it) }
        listOf("QUEUED", "RUNNING").forEach { assertFalse(KmpRunState.isTerminal(it), it) }
    }

    @Test
    fun shouldDecodeTheRunReferencesOfTheScheduleAnswerAndOfAReprocess() {
        val schedule =
            KmpJson.decodeFromString<KmpScheduleRun>(
                """{"outcome":"SUCCEEDED","startedAt":"2026-11-18T10:00:00Z","durationMillis":3,"failure":null,
                "detail":null,"run":{"id":"r","kind":"SCHEDULE","name":"n"},
                "follows":{"id":"f","kind":"ENRICHMENT","name":"track-tags"}}"""
            )
        val reprocess =
            KmpJson.decodeFromString<KmpReprocessResult>(
                """{"reason":"QUEUED","batches":1,"queued":1,"skippedReverted":0,"deferred":0,"nextAfter":null,
                "resumeAt":null,"run":{"id":"r","kind":"ENRICHMENT","name":"track-tags"}}"""
            )

        assertEquals(KmpRunRef("f", "ENRICHMENT", "track-tags"), schedule.follows)
        assertEquals("r", schedule.run?.id)
        assertEquals("r", reprocess.run?.id)
        assertNull(KmpJson.decodeFromString<KmpReprocessResult>("""{"reason":"NOTHING_TO_DO"}""").run)
    }

    @Test
    fun shouldStartAScheduleRunAtOnceAndListAndRunNow() = runTest {
        val sent = Sent()
        val started =
            """{"run":{"id":"s1","kind":"SCHEDULE","name":"nightly"},"report":${FINISHED.replace("DONE", "QUEUED")}}"""

        val result = KmpScheduleAdmin(transport(sent, started), SERVICE).start("nightly")

        assertEquals(HttpMethod.Post, sent.method)
        assertEquals("/admin/schedules/nightly/runs", sent.path)
        assertEquals("s1", result.run.id)
        assertEquals(KmpRunState.QUEUED, result.report.state)

        val listing = """[{"name":"nightly","kind":"CRON","enabled":true,"runNowInProgress":false}]"""
        assertEquals("nightly", KmpScheduleAdmin(transport(sent, listing), SERVICE).list().single().name)
        assertEquals(HttpMethod.Get, sent.method)

        val run = """{"outcome":"SUCCEEDED","startedAt":"2026-11-18T10:00:00Z","durationMillis":3}"""
        assertEquals("SUCCEEDED", KmpScheduleAdmin(transport(sent, run), SERVICE).runNow("nightly").outcome)
        assertEquals("/admin/schedules/nightly/run", sent.path)
    }

    @Test
    fun shouldFailWhenTheRunIsNotFound() = runTest {
        val admin = KmpRunProgressAdmin(transport(Sent(), "", HttpStatusCode.NotFound), SERVICE)

        val failure = assertFailsWith<KmpClientException> { admin.read(KmpRunRef("x", "ENRICHMENT", "t")) }

        assertEquals(KmpFailureKind.NOT_FOUND, failure.failure.kind)
    }
}
