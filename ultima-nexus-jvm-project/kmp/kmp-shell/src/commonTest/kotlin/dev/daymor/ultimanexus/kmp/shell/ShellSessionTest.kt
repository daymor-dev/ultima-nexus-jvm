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

package dev.daymor.ultimanexus.kmp.shell

import dev.daymor.ultimanexus.kmp.account.AccountSessionState
import dev.daymor.ultimanexus.kmp.account.StoredLogin
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.respondError
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.test.runTest

/** Tests for [shellSession]. */
class ShellSessionTest {

    @Test
    fun shouldStartUnknownAndRestoreToSignedOutWhenNothingIsStored() = runTest {
        var engines = 0
        val session =
            shellSession(
                engine = {
                    engines++
                    MockEngine { respondError(HttpStatusCode.Unauthorized) }
                },
                apiUrl = "http://localhost:8080/api",
            )

        assertEquals(AccountSessionState.Unknown, session.state.value)
        assertEquals(AccountSessionState.SignedOut(null), session.restore())
        assertEquals(2, engines, "the anonymous and the authenticated client must not share an engine")
    }

    @Test
    fun shouldSendTheChosenLanguageOnBothAccountClients() = runTest {
        var language: String? = "fr"
        val sent = mutableListOf<String?>()
        val session =
            shellSession(
                engine = {
                    MockEngine { request ->
                        sent += request.headers[HttpHeaders.AcceptLanguage]
                        respondError(HttpStatusCode.BadRequest)
                    }
                },
                apiUrl = "http://localhost:8080/api",
                acceptLanguage = { language },
            )

        runCatching { session.signIn("someone", "a-password") }
        runCatching { session.account.forgotPassword("someone@example.test") }
        language = null
        runCatching { session.account.forgotPassword("someone@example.test") }

        assertEquals(listOf<String?>("fr", "fr", null), sent)
    }

    @Test
    fun shouldOfferTheLoginToThePasswordManagerOnlyOnceTheServerAcceptedIt() = runTest {
        var accept = false
        val offered = mutableListOf<StoredLogin>()
        val session =
            shellSession(
                engine = {
                    MockEngine {
                        if (accept) respond("", HttpStatusCode.NoContent) else respondError(HttpStatusCode.Conflict)
                    }
                },
                apiUrl = "http://localhost:8080/api",
                logins = { login -> offered += login },
            )

        runCatching { session.register("someone", "someone@example.test", "a-long-password") }
        assertEquals(emptyList(), offered, "a refused registration must not be offered for saving")

        accept = true
        session.register("someone", "someone@example.test", "a-long-password")

        assertEquals(listOf(StoredLogin("someone", "a-long-password")), offered)
    }
}
