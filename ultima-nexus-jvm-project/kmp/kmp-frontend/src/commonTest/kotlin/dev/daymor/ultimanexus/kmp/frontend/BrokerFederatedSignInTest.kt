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

import dev.daymor.ultimanexus.kmp.client.InMemoryTokenStore
import dev.daymor.ultimanexus.kmp.client.KmpClientException
import dev.daymor.ultimanexus.kmp.client.KmpFailureKind
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.forms.FormDataContent
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.Url
import io.ktor.http.headersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.test.runTest

/**
 * Tests for [BrokerFederatedSignIn], against a faked engine and a faked browser.
 *
 * The browser stands in for the provider round trip: it reads the start address it was handed and comes back the way
 * the server's callback would — with a code and the attempt's own `state`, or with something else. The engine stands in
 * for the redemption endpoint.
 */
class BrokerFederatedSignInTest {

    private companion object {

        const val SERVER = "https://notes.example.test"
        const val CLIENT_ID = "desktop"
        const val REDIRECT = "http://127.0.0.1:53817/callback"
        const val GOOGLE = "google"
        const val CODE = "one-time-code"
        const val ISSUED = "issued-access-token"
        const val SESSION_TOKEN = "session-access-token"
        const val NOT_KEPT = "the device could not keep the session"
        const val TOKEN_RESPONSE = """{"access_token":"issued-access-token","token_type":"Bearer","expires_in":900}"""
        val NOW: Instant = Instant.parse("2026-09-27T10:00:00Z")
    }

    /** Every request the faked server received. */
    private val received = mutableListOf<HttpRequestData>()

    private val clock =
        object : Clock {
            override fun now(): Instant = NOW
        }

    private fun server(status: HttpStatusCode, body: String = ""): HttpClient =
        HttpClient(
            MockEngine { request ->
                received += request
                respond(body, status, headersOf(HttpHeaders.ContentType, "application/json"))
            }
        )

    /** A browser whose provider signs the person in and answers with the attempt's `state`. */
    private val signingBrowser = AuthorizationBrowser { authorizeUrlFor ->
        val start = Url(authorizeUrlFor(REDIRECT))
        BrowserReturn.Redirected(REDIRECT, "$REDIRECT?code=$CODE&state=${start.parameters["state"]}")
    }

    private fun signIn(client: HttpClient, browser: AuthorizationBrowser, tokens: InMemoryTokenStore) =
        signIn(client, browser, FederatedTokenAdoption.storingIn(tokens))

    private fun signIn(client: HttpClient, browser: AuthorizationBrowser, adoption: FederatedTokenAdoption) =
        BrokerFederatedSignIn(client, SERVER, CLIENT_ID, browser, adoption, clock)

    @Test
    fun shouldStoreIssuedTokenWhenCodeIsRedeemed() = runTest {
        val tokens = InMemoryTokenStore()

        signIn(server(HttpStatusCode.OK, TOKEN_RESPONSE), signingBrowser, tokens).authenticate(GOOGLE)

        assertEquals(ISSUED, tokens.read()?.accessToken)
    }

    @Test
    fun shouldReportSucceededWhenStoreKeepsToken() = runTest {
        val result =
            signIn(server(HttpStatusCode.OK, TOKEN_RESPONSE), signingBrowser, InMemoryTokenStore()).authenticate(GOOGLE)

        assertIs<FederatedSignInResult.Succeeded>(result)
    }

    @Test
    fun shouldReportAdoptionFailureWhenAppCannotKeepToken() = runTest {
        val refusing = FederatedTokenAdoption { FederatedSignInResult.Failed(FederatedFailureKind.UNKNOWN, NOT_KEPT) }

        val result = signIn(server(HttpStatusCode.OK, TOKEN_RESPONSE), signingBrowser, refusing).authenticate(GOOGLE)

        assertEquals(FederatedSignInResult.Failed(FederatedFailureKind.UNKNOWN, NOT_KEPT), result)
    }

    @Test
    fun shouldHandAdoptionIssuedToken() = runTest {
        var adopted: String? = null
        val recording = FederatedTokenAdoption { token ->
            adopted = token.accessToken
            FederatedSignInResult.Succeeded
        }

        signIn(server(HttpStatusCode.OK, TOKEN_RESPONSE), signingBrowser, recording).authenticate(GOOGLE)

        assertEquals(ISSUED, adopted)
    }

    @Test
    fun shouldMeasureTokenExpiryFromNow() = runTest {
        val tokens = InMemoryTokenStore()

        signIn(server(HttpStatusCode.OK, TOKEN_RESPONSE), signingBrowser, tokens).authenticate(GOOGLE)

        assertEquals(Instant.parse("2026-09-27T10:15:00Z"), tokens.read()?.expiresAt)
    }

    @Test
    fun shouldRedeemWithVerifierProvingTheChallengeSent() = runTest {
        var challenge: String? = null
        val browser = AuthorizationBrowser { authorizeUrlFor ->
            val start = Url(authorizeUrlFor(REDIRECT))
            challenge = start.parameters["code_challenge"]
            BrowserReturn.Redirected(REDIRECT, "$REDIRECT?code=$CODE&state=${start.parameters["state"]}")
        }

        signIn(server(HttpStatusCode.OK, TOKEN_RESPONSE), browser, InMemoryTokenStore()).authenticate(GOOGLE)

        val verifier = (received.single().body as FormDataContent).formData["code_verifier"].orEmpty()
        assertEquals(challenge, ProofKey.challengeOf(verifier))
    }

    @Test
    fun shouldStartAtBrokerAddressWithClientRedirectAndS256() = runTest {
        var start: Url? = null
        val browser = AuthorizationBrowser { authorizeUrlFor ->
            start = Url(authorizeUrlFor(REDIRECT))
            BrowserReturn.Dismissed
        }

        signIn(server(HttpStatusCode.OK), browser, InMemoryTokenStore()).authenticate(GOOGLE)

        val opened = start
        assertTrue(
            opened != null &&
                opened.encodedPath == "/oauth2/broker/authorize/google" &&
                opened.parameters["client_id"] == CLIENT_ID &&
                opened.parameters["redirect_uri"] == REDIRECT &&
                opened.parameters["code_challenge_method"] == "S256"
        )
    }

    @Test
    fun shouldRefuseRedirectCarryingAnotherState() = runTest {
        val foreign = AuthorizationBrowser { BrowserReturn.Redirected(REDIRECT, "$REDIRECT?code=$CODE&state=other") }

        val result =
            signIn(server(HttpStatusCode.OK, TOKEN_RESPONSE), foreign, InMemoryTokenStore()).authenticate(GOOGLE)

        assertEquals(FederatedSignInResult.Failed(FederatedFailureKind.FOREIGN_REDIRECT), result)
    }

    @Test
    fun shouldNotRedeemCodeFromForeignRedirect() = runTest {
        val foreign = AuthorizationBrowser { BrowserReturn.Redirected(REDIRECT, "$REDIRECT?code=$CODE&state=other") }

        signIn(server(HttpStatusCode.OK, TOKEN_RESPONSE), foreign, InMemoryTokenStore()).authenticate(GOOGLE)

        assertTrue(received.isEmpty())
    }

    @Test
    fun shouldReportCancelledWhenPersonDeclinesAtProvider() = runTest {
        val declining = AuthorizationBrowser { authorizeUrlFor ->
            val start = Url(authorizeUrlFor(REDIRECT))
            BrowserReturn.Redirected(REDIRECT, "$REDIRECT?error=access_denied&state=${start.parameters["state"]}")
        }

        val result = signIn(server(HttpStatusCode.OK), declining, InMemoryTokenStore()).authenticate(GOOGLE)

        assertIs<FederatedSignInResult.Cancelled>(result)
    }

    @Test
    fun shouldReportRefusedAndStoreNothingWhenServerRefusesCode() = runTest {
        val tokens = InMemoryTokenStore()

        val result =
            signIn(server(HttpStatusCode.BadRequest, """{"error":"invalid_grant"}"""), signingBrowser, tokens)
                .authenticate(GOOGLE)

        assertEquals(FederatedFailureKind.REFUSED, (result as FederatedSignInResult.Failed).kind)
        assertNull(tokens.read())
    }

    @Test
    fun shouldReportTakenWhenConnectedProviderOpensAnotherAccount() = runTest {
        val result =
            signIn(server(HttpStatusCode.Conflict), signingBrowser, InMemoryTokenStore()).connect(GOOGLE, SESSION_TOKEN)

        assertEquals(FederatedSignInResult.Failed(FederatedFailureKind.TAKEN), result)
    }

    @Test
    fun shouldConnectWithSignedInSessionToken() = runTest {
        signIn(server(HttpStatusCode.NoContent), signingBrowser, InMemoryTokenStore()).connect(GOOGLE, SESSION_TOKEN)

        assertEquals("Bearer $SESSION_TOKEN", received.single().headers[HttpHeaders.Authorization])
    }

    @Test
    fun shouldListProvidersInServerOrder() = runTest {
        val client = server(HttpStatusCode.OK, """{"providers":["google","github"]}""")

        val providers = signIn(client, signingBrowser, InMemoryTokenStore()).providers()

        assertEquals(listOf("google", "github"), providers)
    }

    @Test
    fun shouldAskProvidersRouteWithoutCredentials() = runTest {
        val client = server(HttpStatusCode.OK, """{"providers":[]}""")

        signIn(client, signingBrowser, InMemoryTokenStore()).providers()

        val request = received.single()
        assertEquals("GET /oauth2/broker/providers", "${request.method.value} ${request.url.encodedPath}")
        assertEquals(SERVER, "${request.url.protocol.name}://${request.url.host}")
        assertNull(request.headers[HttpHeaders.Authorization])
    }

    @Test
    fun shouldListNoProvidersWhenServerOffersNone() = runTest {
        val client = server(HttpStatusCode.OK, "{}")

        assertEquals(emptyList(), signIn(client, signingBrowser, InMemoryTokenStore()).providers())
    }

    @Test
    fun shouldFailAsThrottledWhenProvidersRouteIsRateLimited() = runTest {
        val client = server(HttpStatusCode.TooManyRequests)

        val failure =
            assertFailsWith<KmpClientException> { signIn(client, signingBrowser, InMemoryTokenStore()).providers() }

        assertEquals(KmpFailureKind.THROTTLED, failure.failure.kind)
        assertEquals(429, failure.status)
    }

    @Test
    fun shouldFailAsServerErrorWhenProvidersRouteFails() = runTest {
        val client = server(HttpStatusCode.InternalServerError)

        val failure =
            assertFailsWith<KmpClientException> { signIn(client, signingBrowser, InMemoryTokenStore()).providers() }

        assertEquals(KmpFailureKind.SERVER_ERROR, failure.failure.kind)
    }

    @Test
    fun shouldFailAsServerErrorWhenProvidersAnswerIsNotJson() = runTest {
        val client = server(HttpStatusCode.OK, "<html>")

        val failure =
            assertFailsWith<KmpClientException> { signIn(client, signingBrowser, InMemoryTokenStore()).providers() }

        assertEquals(KmpFailureKind.SERVER_ERROR, failure.failure.kind)
    }

    @Test
    fun shouldFailAsOfflineWhenProvidersRouteIsUnreachable() = runTest {
        val client = HttpClient(MockEngine { throw IllegalStateException("no route to host") })

        val failure =
            assertFailsWith<KmpClientException> { signIn(client, signingBrowser, InMemoryTokenStore()).providers() }

        assertEquals(KmpFailureKind.OFFLINE, failure.failure.kind)
    }
}
