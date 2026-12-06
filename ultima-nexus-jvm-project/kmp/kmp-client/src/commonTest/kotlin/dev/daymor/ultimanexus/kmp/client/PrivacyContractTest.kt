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
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive

/**
 * Reading the data-subject contract as the server speaks it.
 *
 * A recorded field value may be any JSON, and the server may add fields this runtime does not know; neither may stop a
 * client from reading the rest.
 */
class PrivacyContractTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun shouldDecodeTheExportTheServerAnswers() {
        val export =
            json.decodeFromString<KmpSubjectExport>(
                """{"subject":{"subjectType":"ACCOUNT","subjectId":"a1","tenant":null},""" +
                    """"generatedAt":"2026-10-22T01:02:03Z","records":[{"entityType":"Team","entityId":"7",""" +
                    """"values":{"name":"Core"}}]}"""
            )

        assertEquals("a1", export.subject.subjectId)
        assertEquals(JsonPrimitive("Core"), export.records.single().values["name"])
    }

    @Test
    fun shouldDecodeTheErasureReportWithItsWithheldHolds() {
        val report =
            json.decodeFromString<KmpErasureReport>(
                """{"subject":{"subjectType":"ACCOUNT","subjectId":"a1"},"erasedAt":"2026-10-22T01:02:03Z",""" +
                    """"erasedBy":null,"erased":[{"entityType":"Team","rowCount":3,"strategy":"ANONYMIZE"}],""" +
                    """"withheld":[{"entityType":"Invoice","reason":"tax","until":null}]}"""
            )

        assertEquals(3L, report.erased.single().rowCount)
        assertEquals("tax", report.withheld.single().reason)
    }

    @Test
    fun shouldEncodeAnErasureRequestWithItsStrategy() {
        assertEquals("""{"strategy":"HARD_DELETE"}""", encodedBody(KmpErasureRequest("HARD_DELETE")))
    }
}
