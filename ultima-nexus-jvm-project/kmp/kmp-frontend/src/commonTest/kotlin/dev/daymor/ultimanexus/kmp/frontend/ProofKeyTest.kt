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

package dev.daymor.ultimanexus.kmp.frontend

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/**
 * Tests for [ProofKey], pinned to the worked example RFC 7636 gives in its Appendix B.
 *
 * The server checks the same example, so the two halves are pinned to one standard rather than to each other.
 */
class ProofKeyTest {

    private companion object {

        const val RFC_VERIFIER = "dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk"
        const val RFC_CHALLENGE = "E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM"

        /** RFC 7636 §4.1: a verifier is 43 to 128 unreserved characters. */
        val VERIFIER_SHAPE = Regex("[A-Za-z0-9._~-]{43,128}")
    }

    @Test
    fun shouldComputeRfcChallengeForRfcVerifier() {
        assertEquals(RFC_CHALLENGE, ProofKey.challengeOf(RFC_VERIFIER))
    }

    @Test
    fun shouldMakeVerifierTheServerAccepts() {
        assertTrue(VERIFIER_SHAPE.matches(ProofKey.newVerifier()))
    }

    @Test
    fun shouldMakeFreshValuesEveryTime() {
        assertNotEquals(ProofKey.newVerifier(), ProofKey.newVerifier())
    }
}
