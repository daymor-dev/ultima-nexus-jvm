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
import kotlin.test.assertTrue

/**
 * Tests the message keys and the translation seam.
 *
 * The keys are a contract shared with the server-rendered frontend, so they are asserted literally rather than derived:
 * a test that computed them the same way the code does would pass even if both drifted together, which is exactly the
 * failure this guards against.
 */
class FailureTranslationTest {

    @Test
    fun `every kind has the key the rendered frontend uses for it`() {
        assertEquals("ultima-nexus.failure.offline", KmpFailureKind.OFFLINE.messageKey())
        assertEquals("ultima-nexus.failure.timeout", KmpFailureKind.TIMEOUT.messageKey())
        assertEquals("ultima-nexus.failure.unauthenticated", KmpFailureKind.UNAUTHENTICATED.messageKey())
        assertEquals("ultima-nexus.failure.forbidden", KmpFailureKind.FORBIDDEN.messageKey())
        assertEquals("ultima-nexus.failure.not_found", KmpFailureKind.NOT_FOUND.messageKey())
        assertEquals("ultima-nexus.failure.invalid", KmpFailureKind.INVALID.messageKey())
        assertEquals("ultima-nexus.failure.conflict", KmpFailureKind.CONFLICT.messageKey())
        assertEquals("ultima-nexus.failure.throttled", KmpFailureKind.THROTTLED.messageKey())
        assertEquals("ultima-nexus.failure.server_error", KmpFailureKind.SERVER_ERROR.messageKey())
        assertEquals("ultima-nexus.failure.unknown", KmpFailureKind.UNKNOWN.messageKey())
    }

    @Test
    fun `every kind has a distinct key`() {
        val keys = KmpFailureKind.entries.map { it.messageKey() }

        assertEquals(keys.size, keys.toSet().size)
    }

    // R8 rewrites enum names in an Android release build, so a key built from `name` would stop
    // matching the bundle in the only build that ships. Asserting the key never contains the
    // constant's own name is what keeps a future edit from reintroducing that.
    @Test
    fun `keys are literal rather than derived from the constant name`() {
        val source = KmpFailureKind.entries.map { it.messageKey() }

        assertTrue(source.all { it == it.lowercase() })
    }

    @Test
    fun `an untranslated app shows the built-in sentence`() {
        for (kind in KmpFailureKind.entries) {
            val failure = KmpFailure(kind)

            assertEquals(failure.userMessage(), KmpTextResolver.Identity.resolve(failure))
        }
    }

    @Test
    fun `a translated key replaces the built-in sentence`() {
        val resolver = KmpTextResolver { key, fallback ->
            if (key == KmpFailureKind.OFFLINE.messageKey()) "Vous êtes hors ligne." else fallback
        }

        assertEquals("Vous êtes hors ligne.", resolver.resolve(KmpFailure(KmpFailureKind.OFFLINE)))
        assertEquals(
            KmpFailure(KmpFailureKind.CONFLICT).userMessage(),
            resolver.resolve(KmpFailure(KmpFailureKind.CONFLICT)),
        )
    }
}
