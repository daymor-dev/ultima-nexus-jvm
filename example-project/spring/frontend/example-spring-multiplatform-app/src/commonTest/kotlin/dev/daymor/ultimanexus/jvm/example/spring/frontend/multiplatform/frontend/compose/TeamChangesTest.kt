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

package dev.daymor.ultimanexus.jvm.example.spring.frontend.multiplatform.frontend.compose

import dev.daymor.ultimanexus.jvm.example.spring.frontend.multiplatform.client.kmp.TeamClient
import dev.daymor.ultimanexus.kmp.client.KmpChange
import dev.daymor.ultimanexus.kmp.client.KmpReconnectPolicy
import dev.daymor.ultimanexus.kmp.client.KtorClientTransport
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.headersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext

/**
 * Subscribes to the live change feed through the generated [TeamClient].
 *
 * The server in this test is a mock engine that answers with the wire format the backend's `@ExposeStream` endpoint
 * documents, so the suite proves the generated `changes()` function, the runtime reader and the DTO the annotation
 * processor wrote into this module agree on it: typed events, `Last-Event-ID` on the reconnect, and a resync.
 */
class TeamChangesTest {

    @Test
    fun shouldFollowTheTeamFeedAcrossAReconnectAndResume() = runTest {
        val resumeIds = mutableListOf<String?>()
        val engine = MockEngine { call ->
            resumeIds += call.headers["Last-Event-ID"]
            val wire =
                if (resumeIds.size == 1) {
                    event(10, "created", "t1", "{\"id\":\"t1\",\"name\":\"field-support\"}") +
                        event(11, "updated", "t1", "{\"id\":\"t1\",\"name\":\"field-ops\"}")
                } else {
                    "id:20\nevent:resync\ndata:{\"sequence\":20,\"reason\":\"replay-window-exceeded\"}\n\n" +
                        event(21, "deleted", "t1", "null")
                }
            respond(content = wire, headers = headersOf(HttpHeaders.ContentType, "text/event-stream"))
        }
        val teams =
            TeamClient(
                KtorClientTransport(HttpClient(engine), baseUrls = mapOf(TeamClient.SERVICE to "https://example.test"))
            )

        // The mock engine answers off the test scheduler, so this runs in real time with a pause too short to notice.
        val changes =
            withContext(Dispatchers.Default) {
                teams.changes(KmpReconnectPolicy(initialPause = 1.milliseconds)).take(4).toList()
            }

        assertIs<KmpChange.Created<*>>(changes[0])
        assertTrue((assertIs<KmpChange.Updated<*>>(changes[1])).entity.toString().contains("field-ops"))
        assertEquals(KmpChange.Resync("replay-window-exceeded", 20L), changes[2])
        assertEquals(KmpChange.Deleted("t1", 21L), changes[3])
        // The mock keeps answering after the fourth change, so only the first two connections are the story.
        assertEquals(listOf(null, "11"), resumeIds.take(2))
    }

    private fun event(id: Long, name: String, entityId: String, payload: String) =
        "id:$id\nevent:$name\ndata:{\"entityType\":\"Team\",\"entityId\":\"$entityId\",\"kind\":\"${name.uppercase()}\"," +
            "\"payload\":$payload}\n\n"
}
