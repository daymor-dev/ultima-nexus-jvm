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
import dev.daymor.ultimanexus.kmp.client.KmpWebhookSecret
import dev.daymor.ultimanexus.kmp.client.KtorClientTransport
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.headersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

/**
 * Rotates a webhook signing secret through the generated [TeamClient].
 *
 * The server answers a rotation with the fresh secret, once and never again, so the generated function must hand that
 * answer back typed rather than drop it: a caller that lost the secret has no other way to learn the new one.
 */
class TeamWebhookSecretTest {

    @Test
    fun shouldReturnTheOneTimeSecretTheRotationAnswers() = runTest {
        val calls = mutableListOf<Pair<HttpMethod, String>>()
        val engine = MockEngine { call ->
            calls += call.method to call.url.encodedPath
            respond(
                content = """{"secret":"whsec_rotated"}""",
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
            )
        }
        val teams =
            TeamClient(
                KtorClientTransport(HttpClient(engine), baseUrls = mapOf(TeamClient.SERVICE to "https://example.test"))
            )

        val rotated = teams.rotateWebhookSecret("sub_1")

        assertEquals(KmpWebhookSecret("whsec_rotated"), rotated)
        assertEquals(HttpMethod.Post, calls.single().first)
        assertTrue(calls.single().second.endsWith("/webhooks/subscriptions/sub_1/rotate-secret"), calls.single().second)
    }
}
