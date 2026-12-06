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
import kotlin.test.assertTrue
import kotlinx.serialization.json.Json

/**
 * Decoding the state of a background derivation as the server answers it.
 *
 * The server writes the status with its last error even when there is none, and may one day add a state this runtime
 * does not know; neither may stop a client from reading the rest.
 */
class JobStatusTest {

    @Test
    fun shouldDecodeTheStatusTheServerAnswers() {
        val status = Json.decodeFromString<KmpJobStatus>("""{"state":"FAILED","attempts":3,"lastError":"timed out"}""")

        assertEquals(KmpJobStatus("FAILED", 3, "timed out"), status)
    }

    @Test
    fun shouldDecodeAStatusWithoutALastError() {
        val status = Json.decodeFromString<KmpJobStatus>("""{"state":"SUCCEEDED","attempts":1,"lastError":null}""")

        assertEquals(null, status.lastError)
    }

    @Test
    fun shouldTellAFinishedJobFromOneStillToRun() {
        assertTrue(KmpJobStatus("SUCCEEDED", 1).isFinished(), "a succeeded job never changes again")
        assertFalse(KmpJobStatus("PENDING", 0).isFinished(), "a pending job is still to run")
    }
}
