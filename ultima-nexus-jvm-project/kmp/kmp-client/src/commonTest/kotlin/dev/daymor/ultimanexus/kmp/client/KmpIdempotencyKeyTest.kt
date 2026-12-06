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

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** The `Idempotency-Key` header and the two refusals the server answers a key with. */
class KmpIdempotencyKeyTest {

    @Test
    fun shouldSendNoHeaderWithoutAKey() {
        assertTrue(idempotencyKeyHeaders(null).isEmpty())
        assertTrue(idempotencyKeyHeaders(" ").isEmpty())
    }

    @Test
    fun shouldSendTheKeyAsAStructuredFieldString() {
        assertEquals(
            mapOf("Idempotency-Key" to "\"8e03978e-40d5-43e8-bc93-6894a57f9324\""),
            idempotencyKeyHeaders("8e03978e-40d5-43e8-bc93-6894a57f9324"),
        )
    }

    @Test
    fun shouldRefuseAKeyThatCouldBreakTheHeader() {
        assertFailsWith<IllegalArgumentException> { idempotencyKeyHeaders("a\"b") }
        assertFailsWith<IllegalArgumentException> { idempotencyKeyHeaders("a\r\nX-Evil: 1") }
        assertFailsWith<IllegalArgumentException> { idempotencyKeyHeaders("a".repeat(256)) }
    }

    @Test
    fun shouldMintARandomKeyEachTime() {
        val first = newIdempotencyKey()
        assertNotEquals(first, newIdempotencyKey())
        assertEquals(1, idempotencyKeyHeaders(first).size)
    }

    @Test
    fun shouldRecogniseOnlyTheInFlightConflict() {
        assertTrue(refusal(409, IDEMPOTENCY_IN_FLIGHT_CODE).isIdempotencyInFlight)
        assertFalse(refusal(409, null).isIdempotencyInFlight)
        assertFalse(refusal(422, IDEMPOTENCY_IN_FLIGHT_CODE).isIdempotencyInFlight)
    }

    @Test
    fun shouldRecogniseOnlyTheReusedKey() {
        assertTrue(refusal(422, IDEMPOTENCY_KEY_REUSED_CODE).isIdempotencyKeyReused)
        assertFalse(refusal(422, null).isIdempotencyKeyReused)
        assertFalse(refusal(409, IDEMPOTENCY_KEY_REUSED_CODE).isIdempotencyKeyReused)
    }

    private fun refusal(status: Int, code: String?) =
        KmpClientException(
            "refused",
            KmpFailure(KmpFailureKind.ofHttpStatus(status)),
            status = status,
            problem = KmpProblem(status = status, code = code),
        )
}
