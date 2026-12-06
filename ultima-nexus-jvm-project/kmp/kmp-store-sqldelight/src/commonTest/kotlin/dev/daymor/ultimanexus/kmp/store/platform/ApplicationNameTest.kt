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

package dev.daymor.ultimanexus.kmp.store.platform

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class ApplicationNameTest {

    @Test
    fun shouldAcceptPlainNames() {
        listOf("sample", "My-App_2", "app.v2", "a", "9lives").forEach { assertEquals(it, requireApplicationName(it)) }
    }

    @Test
    fun shouldRefuseAnythingThatCouldLeaveTheApplicationsOwnDirectory() {
        listOf("", " ", "../x", "a/b", "a\\b", ".hidden", "-flag", "a b", "a\u0000b", "..", "caf\u00e9").forEach {
            assertFailsWith<IllegalArgumentException>("'$it' must be refused") { requireApplicationName(it) }
        }
    }

    @Test
    fun shouldRefuseANameOverTheLimit() {
        assertEquals("a".repeat(MAX_APPLICATION_NAME), requireApplicationName("a".repeat(MAX_APPLICATION_NAME)))
        assertFailsWith<IllegalArgumentException> { requireApplicationName("a".repeat(MAX_APPLICATION_NAME + 1)) }
    }

    @Test
    fun shouldFileThePlatformDatabaseUnderTheValidatedName() {
        assertEquals("sample-offline.db", offlineDatabaseName("sample"))
        assertTrue(runCatching { offlineDatabaseName("../sample") }.isFailure)
    }
}
