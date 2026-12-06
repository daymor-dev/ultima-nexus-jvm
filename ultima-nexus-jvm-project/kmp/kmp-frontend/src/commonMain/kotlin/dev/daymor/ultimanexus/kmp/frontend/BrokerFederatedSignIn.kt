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

import dev.daymor.ultimanexus.kmp.client.KmpClientException
import dev.daymor.ultimanexus.kmp.client.KmpFailure
import dev.daymor.ultimanexus.kmp.client.KmpFailureKind
import dev.daymor.ultimanexus.kmp.client.KmpToken
import io.ktor.client.HttpClient
import io.ktor.client.request.forms.submitForm
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.Parameters
import io.ktor.http.URLBuilder
import io.ktor.http.appendPathSegments
import io.ktor.http.parameters
import io.ktor.http.parseQueryString
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

/**
 * Signs in through a provider against a server in the framework's broker mode, on every platform.
 *
 * One attempt is: a fresh PKCE verifier and `state`; the platform's [browser] sent to the server's start address; the
 * redirect it comes back with checked against that `state`; and the one-time code in it redeemed, with the verifier,
 * for the server's own credential — which is handed to [adoption]. [FederatedTokenAdoption.storingIn] writes it to the
 * store a generated client's `StoredTokenCredentials` reads, so every generated client is signed in from the next call
 * on; an app that owns its session itself adopts it there instead. The provider's own tokens and secret never reach the
 * app.
 *
 * **What the outcome says, and what it does not.** A cancellation — the person closing the page, or declining at the
 * provider — is [FederatedSignInResult.Cancelled], never a failure. Everything else that goes wrong is
 * [FederatedSignInResult.Failed] with a [FederatedFailureKind]; a refusal by the server's account link is
 * indistinguishable from any other refusal, because telling them apart would tell the caller whether an account exists.
 * An adoption that cannot keep the credential decides the outcome too: what it returns is what the sign-in reports, so
 * a session the device could not keep is never reported as a sign-in that succeeded.
 *
 * [providers] lists the providers the server offers, so a signed-out app knows which buttons to draw.
 *
 * [connect] attaches the provider to the account already signed in: the resulting code is redeemed with that session's
 * token instead of for one.
 *
 * ```kotlin
 * val tokens = InMemoryTokenStore()
 * val signIn = BrokerFederatedSignIn(
 *     httpClient = HttpClient(),
 *     serverUrl = "https://notes.example.com",
 *     clientId = "desktop",
 *     browser = LoopbackAuthorizationBrowser(),
 *     adoption = FederatedTokenAdoption.storingIn(tokens),
 * )
 * when (signIn.authenticate("google")) {
 *     is FederatedSignInResult.Succeeded -> showNotes()
 *     is FederatedSignInResult.Cancelled -> Unit
 *     is FederatedSignInResult.Failed -> showFailure()
 * }
 * ```
 *
 * @param httpClient the client the redemption is sent with; it needs no credentials of its own.
 * @param serverUrl the server's address, without the API prefix.
 * @param clientId this app's client id, as the server registers it.
 * @param browser this platform's way to a sign-in page and back.
 * @param adoption takes over the credential a sign-in receives, and may still refuse the sign-in.
 * @param clock the clock the credential's expiry is measured against.
 */
public class BrokerFederatedSignIn(
    private val httpClient: HttpClient,
    serverUrl: String,
    private val clientId: String,
    private val browser: AuthorizationBrowser,
    private val adoption: FederatedTokenAdoption,
    private val clock: Clock = Clock.System,
) : FederatedSignIn, FederatedConnection {

    private val server = serverUrl.trimEnd('/')

    override suspend fun authenticate(provider: String): FederatedSignInResult =
        roundTrip(provider, SIGN_IN) { redirectUri, code, verifier -> redeem(redirectUri, code, verifier) }

    override suspend fun connect(provider: String, accessToken: String): FederatedSignInResult =
        roundTrip(provider, CONNECT) { redirectUri, code, verifier -> attach(accessToken, redirectUri, code, verifier) }

    /**
     * The providers the server offers for sign-in, by registration id, in the server's configuration order.
     *
     * Asks `GET /oauth2/broker/providers`, which is open to anyone: no credential is sent, so it works before anybody
     * is signed in. Pass each id to [authenticate] (or, with a session, to [connect]). A server that offers none
     * answers an empty list.
     *
     * @return the registration ids, empty when the server offers none.
     * @throws KmpClientException when the server cannot be reached ([KmpFailureKind.OFFLINE]), refuses the call
     *   ([KmpFailureKind.THROTTLED] when rate limited, otherwise [KmpFailureKind.SERVER_ERROR] or
     *   [KmpFailureKind.UNKNOWN] by status), or answers something that is not a provider list.
     */
    public suspend fun providers(): List<String> {
        val response =
            reaching { httpClient.get("$server$PROVIDERS_PATH") }
                ?: throw KmpClientException(
                    "The broker at $server could not be reached.",
                    KmpFailure(KmpFailureKind.OFFLINE, "No response from $PROVIDERS_PATH."),
                )

        if (response.status != HttpStatusCode.OK) {
            val kind =
                when {
                    response.status == HttpStatusCode.TooManyRequests -> KmpFailureKind.THROTTLED
                    response.status.value >= SERVER_ERROR_FLOOR -> KmpFailureKind.SERVER_ERROR
                    else -> KmpFailureKind.UNKNOWN
                }

            throw KmpClientException(
                "The broker answered $PROVIDERS_PATH with ${response.status}.",
                KmpFailure(kind, response.status.toString()),
                status = response.status.value,
            )
        }

        return providersOf(response.bodyAsText())
            ?: throw KmpClientException(
                "The broker answered $PROVIDERS_PATH with something that is not a provider list.",
                KmpFailure(KmpFailureKind.SERVER_ERROR, "Unreadable answer from $PROVIDERS_PATH."),
            )
    }

    // The ids of {"providers":["google","github"]}, or null when the answer is not that shape. A missing key is an
    // empty list; a non-string entry makes the whole answer unreadable rather than silently dropped.
    private fun providersOf(body: String): List<String>? {
        val json = runCatching { Json.parseToJsonElement(body).jsonObject }.getOrNull() ?: return null
        val listed = json[PROVIDERS] ?: return emptyList()
        val entries = runCatching { listed.jsonArray }.getOrNull() ?: return null
        val ids = entries.map { (it as? JsonPrimitive)?.takeIf { entry -> entry.isString }?.content }

        return if (ids.any { it == null }) null else ids.filterNotNull()
    }

    /**
     * The address the browser opens to start an attempt.
     *
     * @param provider the provider's registration id.
     * @param intent `sign_in` or `connect`.
     * @param redirectUri the redirect URI the platform listens on.
     * @param state this attempt's `state`.
     * @param challenge the `S256` challenge of this attempt's verifier.
     * @return the start address.
     */
    internal fun authorizeUrl(
        provider: String,
        intent: String,
        redirectUri: String,
        state: String,
        challenge: String,
    ): String =
        URLBuilder(server)
            .apply {
                appendPathSegments(OAUTH2, BROKER, AUTHORIZE, provider)
                parameters.append(CLIENT_ID, clientId)
                parameters.append(REDIRECT_URI, redirectUri)
                parameters.append(STATE, state)
                parameters.append(CODE_CHALLENGE, challenge)
                parameters.append(CODE_CHALLENGE_METHOD, ProofKey.S256)
                parameters.append(INTENT, intent)
            }
            .buildString()

    private suspend fun roundTrip(
        provider: String,
        intent: String,
        exchange: suspend (redirectUri: String, code: String, verifier: String) -> FederatedSignInResult,
    ): FederatedSignInResult {
        val verifier = ProofKey.newVerifier()
        val state = ProofKey.newState()
        val challenge = ProofKey.challengeOf(verifier)
        val returned =
            browser.authorize { redirectUri -> authorizeUrl(provider, intent, redirectUri, state, challenge) }

        return when (returned) {
            is BrowserReturn.Dismissed -> FederatedSignInResult.Cancelled
            is BrowserReturn.Failed -> FederatedSignInResult.Failed(FederatedFailureKind.BROWSER, returned.reason)
            is BrowserReturn.Redirected ->
                when (val result = BrokerRedirect.of(returned.url, state)) {
                    is BrokerRedirect.Code -> exchange(returned.redirectUri, result.code, verifier)
                    is BrokerRedirect.Declined -> FederatedSignInResult.Cancelled
                    is BrokerRedirect.Invalid -> FederatedSignInResult.Failed(result.kind, result.detail)
                }
        }
    }

    private suspend fun redeem(redirectUri: String, code: String, verifier: String): FederatedSignInResult {
        val response =
            reaching { httpClient.submitForm("$server$TOKEN_PATH", form(code, redirectUri, verifier)) }
                ?: return FederatedSignInResult.Failed(FederatedFailureKind.OFFLINE)

        if (response.status != HttpStatusCode.OK) {
            return FederatedSignInResult.Failed(FederatedFailureKind.REFUSED, response.status.toString())
        }

        val token =
            tokenOf(response.bodyAsText())
                ?: return FederatedSignInResult.Failed(FederatedFailureKind.UNKNOWN, "the server sent no access token")

        return adoption.adopt(token)
    }

    private suspend fun attach(
        accessToken: String,
        redirectUri: String,
        code: String,
        verifier: String,
    ): FederatedSignInResult {
        val response =
            reaching {
                httpClient.submitForm("$server$CONNECT_PATH", form(code, redirectUri, verifier)) {
                    header(HttpHeaders.Authorization, BEARER_PREFIX + accessToken)
                }
            } ?: return FederatedSignInResult.Failed(FederatedFailureKind.OFFLINE)

        return when (response.status) {
            HttpStatusCode.NoContent -> FederatedSignInResult.Succeeded
            HttpStatusCode.Conflict -> FederatedSignInResult.Failed(FederatedFailureKind.TAKEN)
            else -> FederatedSignInResult.Failed(FederatedFailureKind.REFUSED, response.status.toString())
        }
    }

    private fun form(code: String, redirectUri: String, verifier: String): Parameters = parameters {
        append(GRANT_TYPE, AUTHORIZATION_CODE)
        append(CODE, code)
        append(CLIENT_ID, clientId)
        append(REDIRECT_URI, redirectUri)
        append(CODE_VERIFIER, verifier)
    }

    /**
     * The credential a token response carries, with its expiry measured from now.
     *
     * @param body the JSON token response (RFC 6749 §5.1).
     * @return the token, or `null` when the body carries none.
     */
    internal fun tokenOf(body: String): KmpToken? {
        val json = runCatching { Json.parseToJsonElement(body).jsonObject }.getOrNull() ?: return null
        val accessToken = json.text(ACCESS_TOKEN) ?: return null
        val expiresIn = json[EXPIRES_IN]?.jsonPrimitive?.longOrNull

        return KmpToken(accessToken, json.text(REFRESH_TOKEN), expiresIn?.let { clock.now() + it.seconds })
    }

    private fun JsonObject.text(name: String): String? = this[name]?.jsonPrimitive?.contentOrNull

    // A request that never reaches the server throws from the engine, in whatever type that engine
    // uses; each shares no supertype but Exception. Cancellation is rethrown, so a screen that is
    // left mid-attempt stops the attempt instead of reporting it offline.
    private suspend fun reaching(call: suspend () -> HttpResponse): HttpResponse? =
        try {
            call()
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (unreachable: Exception) {
            null
        }

    private companion object {

        const val OAUTH2 = "oauth2"
        const val BROKER = "broker"
        const val AUTHORIZE = "authorize"
        const val TOKEN_PATH = "/oauth2/broker/token"
        const val CONNECT_PATH = "/oauth2/broker/connect"
        const val PROVIDERS_PATH = "/oauth2/broker/providers"
        const val PROVIDERS = "providers"
        const val SERVER_ERROR_FLOOR = 500
        const val SIGN_IN = "sign_in"
        const val CONNECT = "connect"
        const val CLIENT_ID = "client_id"
        const val REDIRECT_URI = "redirect_uri"
        const val STATE = "state"
        const val CODE_CHALLENGE = "code_challenge"
        const val CODE_CHALLENGE_METHOD = "code_challenge_method"
        const val INTENT = "intent"
        const val GRANT_TYPE = "grant_type"
        const val AUTHORIZATION_CODE = "authorization_code"
        const val CODE = "code"
        const val CODE_VERIFIER = "code_verifier"
        const val ACCESS_TOKEN = "access_token"
        const val REFRESH_TOKEN = "refresh_token"
        const val EXPIRES_IN = "expires_in"
        const val BEARER_PREFIX = "Bearer "
    }
}

/**
 * What a redirect URL carries back from a sign-in page, checked against the attempt's `state`.
 *
 * A redirect whose `state` does not match is refused before anything else is read from it: it is the reply to some
 * other request — possibly one somebody else started, to sign this app in as them.
 */
internal sealed interface BrokerRedirect {

    /** A one-time code for this attempt. */
    data class Code(val code: String) : BrokerRedirect

    /** The person declined at the provider. */
    data object Declined : BrokerRedirect

    /** Anything else, with the server's own `error` code as [detail] when it sent one. */
    data class Invalid(val kind: FederatedFailureKind, val detail: String? = null) : BrokerRedirect

    companion object {

        private const val ACCESS_DENIED = "access_denied"

        /**
         * Reads a redirect URL.
         *
         * Parsed as text rather than as a URL, because the redirect may use a private-use scheme
         * (`com.example.app:/callback`) that URL parsers treat inconsistently.
         *
         * @param url the full address the browser was sent to.
         * @param expectedState the `state` this attempt sent.
         */
        fun of(url: String, expectedState: String): BrokerRedirect {
            val query = url.substringBefore('#').substringAfter('?', missingDelimiterValue = "")
            val parameters = parseQueryString(query)

            if (parameters["state"] != expectedState) {
                return Invalid(FederatedFailureKind.FOREIGN_REDIRECT)
            }

            val error = parameters["error"]
            val code = parameters["code"]

            return when {
                error == ACCESS_DENIED -> Declined
                error != null || code.isNullOrBlank() -> Invalid(FederatedFailureKind.REFUSED, error)
                else -> Code(code)
            }
        }
    }
}
