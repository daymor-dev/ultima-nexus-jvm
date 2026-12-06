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

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.serialization.json.Json

/**
 * Decoding what a scheduled run did, as the server's schedule routes answer it.
 *
 * A run-now answer without the detail said only `SUCCEEDED`; the detail is what tells "nothing to do" from "did
 * nothing", and a client must read it, read a run without it, and survive a reason a newer server adds.
 */
class ScheduleRunDetailTest {

    private val nothingToDo =
        """
        {"outcome":"SUCCEEDED","startedAt":"2026-11-17T10:00:00Z","durationMillis":10,"failure":null,
         "detail":{"reason":"NOTHING_PENDING","messageKey":"ultima-nexus.schedule.run.nothing-pending",
                   "counts":{"batches":0,"queued":0},"resumeAt":null}}
        """
            .trimIndent()

    @Test
    fun shouldDecodeTheRunNowAnswerThatFoundNothingToDo() {
        val run = Json.decodeFromString<KmpScheduleRun>(nothingToDo)

        assertEquals("SUCCEEDED", run.outcome)
        val detail = assertNotNull(run.detail)
        assertEquals("ultima-nexus.schedule.run.nothing-pending", detail.messageKey)
        assertTrue(detail.isNothingToDo(), "nothing pending is nothing to do")
        assertFalse(detail.isHeldBack(), "nothing pending left no work undone")
        assertEquals(0L, detail.count("queued"))
    }

    @Test
    fun shouldDecodeARunThatDidNotReportAnything() {
        val run =
            Json.decodeFromString<KmpScheduleRun>(
                """{"outcome":"SUCCEEDED","startedAt":"2026-11-17T10:00:00Z","durationMillis":10,"failure":null,"detail":null}"""
            )

        assertNull(run.detail)
    }

    @Test
    fun shouldDecodeARunFromAServerThatPredatesTheDetail() {
        val run =
            Json.decodeFromString<KmpScheduleRun>(
                """{"outcome":"FAILED","startedAt":"2026-11-17T10:00:00Z","durationMillis":3,"failure":"boom"}"""
            )

        assertEquals("boom", run.failure)
        assertNull(run.detail)
    }

    @Test
    fun shouldCountWhatWasQueuedAndTellAQuotaHoldingTheRestBack() {
        val detail =
            Json.decodeFromString<KmpRunDetail>(
                """{"reason":"QUOTA_EXHAUSTED","messageKey":"ultima-nexus.schedule.run.quota-exhausted","counts":{"queued":7},"resumeAt":"2026-11-18T00:00:00Z"}"""
            )

        assertEquals(7L, detail.count("queued"))
        assertEquals(0L, detail.count("removed"))
        assertEquals("2026-11-18T00:00:00Z", detail.resumeAt)
        assertTrue(detail.isHeldBack(), "a spent quota holds work back")
        assertFalse(detail.isNothingToDo())
    }

    @Test
    fun shouldKeepAReasonThisRuntimeDoesNotKnow() {
        val detail =
            Json.decodeFromString<KmpRunDetail>(
                """{"reason":"SOMETHING_NEW","messageKey":"app.something.new","counts":{}}"""
            )

        assertEquals("SOMETHING_NEW", detail.reason)
        assertFalse(detail.isNothingToDo())
        assertFalse(detail.isHeldBack())
    }

    @Test
    fun shouldDecodeTheListingWithTheLastRunAndItsDetail() {
        val schedules =
            Json.decodeFromString<List<KmpSchedule>>(
                """[{"name":"ai-enrichment-sweep:track-tags","kind":"FIXED_DELAY","enabled":true,"runNowInProgress":false,"cadence":"PT15M","nextRunAt":"2026-11-17T10:15:00Z","lastRun":$nothingToDo}]"""
            )

        val schedule = schedules.single()
        assertEquals("PT15M", schedule.cadence)
        assertTrue(assertNotNull(assertNotNull(schedule.lastRun).detail).isNothingToDo())
    }
}
