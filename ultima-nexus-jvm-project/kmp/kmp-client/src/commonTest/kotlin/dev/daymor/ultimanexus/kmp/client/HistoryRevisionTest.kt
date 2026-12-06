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
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive

/**
 * Decoding a revision of an entity's history as the server answers it.
 *
 * A field cleared by a change is recorded as `null`, and the server may add fields this runtime does not know; neither
 * may stop a client from reading the rest.
 */
class HistoryRevisionTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun shouldDecodeTheRevisionTheServerAnswers() {
        val revision =
            json.decodeFromString<KmpHistoryRevision>(
                """{"entityType":"Team","entityId":"7","revision":2,"kind":"UPDATED","changedBy":"ana",""" +
                    """"changedAt":"2026-10-22T01:02:03Z","state":{"name":"Core","note":null}}"""
            )

        assertEquals("Team", revision.entityType)
        assertEquals(2L, revision.revision)
        assertEquals("UPDATED", revision.kind)
        assertEquals("ana", revision.changedBy)
        assertEquals(JsonPrimitive("Core"), revision.state["name"])
        assertEquals(JsonNull, revision.state["note"])
    }

    @Test
    fun shouldDecodeARevisionWithoutAChangingPrincipal() {
        val revision =
            json.decodeFromString<KmpHistoryRevision>(
                """{"entityType":"Team","entityId":"7","revision":1,"kind":"CREATED","changedBy":null,""" +
                    """"changedAt":"2026-10-22T01:02:03Z","state":{},"extra":1}"""
            )

        assertEquals(null, revision.changedBy)
        assertEquals(emptyMap(), revision.state)
    }
}
