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

package dev.daymor.ultimanexus.kmp.account

import dev.daymor.ultimanexus.kmp.client.InMemoryTokenStore
import dev.daymor.ultimanexus.kmp.client.KmpClientCredentials
import dev.daymor.ultimanexus.kmp.client.KmpJson
import dev.daymor.ultimanexus.kmp.client.KmpToken
import dev.daymor.ultimanexus.kmp.client.KmpTokenStore
import dev.daymor.ultimanexus.kmp.client.KtorClientTransport
import dev.daymor.ultimanexus.kmp.client.kmpHttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.ContentType
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.headers
import io.ktor.http.headersOf
import kotlin.concurrent.atomics.AtomicReference
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/**
 * An append-only list that can be read from one thread while the mock engine appends from another.
 *
 * Every append replaces an immutable list in an atomic reference, so a reader holds a complete snapshot and never sees
 * a list change under it.
 */
@OptIn(ExperimentalAtomicApi::class)
internal class AppendLog<T> {

    private val items = AtomicReference<List<T>>(emptyList())

    /** Adds [item] after everything added before it. */
    operator fun plusAssign(item: T) {
        while (true) {
            val current = items.load()

            if (items.compareAndSet(current, current + item)) {
                return
            }
        }
    }

    /** Whether nothing was added yet. */
    fun isEmpty(): Boolean = items.load().isEmpty()

    /** Everything added so far, in order. */
    fun toList(): List<T> = items.load()
}

/** The base URL every test transport resolves the account service to. */
internal const val BASE_URL = "https://account.test"

/**
 * Builds an unsigned JWT carrying [claims]; the client reads claims and verifies nothing, so a signature adds nothing.
 */
@OptIn(ExperimentalEncodingApi::class)
internal fun jwt(claims: Map<String, String>): String {
    val encoder = Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT)
    val header = encoder.encode("""{"alg":"HS256","typ":"JWT"}""".encodeToByteArray())
    val payload =
        encoder.encode(claims.entries.joinToString(",", "{", "}") { (k, v) -> "\"$k\":$v" }.encodeToByteArray())

    return "$header.$payload.signature"
}

/** Answers a token body. */
internal fun MockRequestHandleScope.tokens(tokens: AccountTokens): HttpResponseData =
    respond(
        KmpJson.encodeToString(AccountTokens.serializer(), tokens),
        HttpStatusCode.OK,
        headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
    )

/** Answers an RFC 9457 problem whose title is [code]. */
internal fun MockRequestHandleScope.problem(
    status: HttpStatusCode,
    code: String,
    challenge: String = "Bearer",
): HttpResponseData =
    respond(
        """{"title":"$code","status":${status.value}}""",
        status,
        headers {
            append(HttpHeaders.ContentType, "application/problem+json")
            append(HttpHeaders.WWWAuthenticate, challenge)
        },
    )

/**
 * A stand-in for the account server: it issues tokens, accepts only the access tokens it issued, and records what it
 * was asked.
 *
 * @property clock the clock the tokens' times are written from.
 */
internal class FakeAccountServer(private val clock: Clock = Clock.System) {

    /** How many token pairs were issued. */
    var issued = 0

    /** Seconds an issued access token lives. */
    var lifetime = 900L

    /** When each refresh call arrived, on the server's clock. */
    val refreshTimes = AppendLog<Instant>()

    /** Every call as `METHOD path`, in order. */
    val log = AppendLog<String>()

    /** The last body sent to each path. */
    val bodies = mutableMapOf<String, String>()

    /** The headers of each call, by `METHOD path`. */
    val lastHeaders = mutableMapOf<String, Headers>()

    /** The access tokens the authenticated routes accept. */
    val accepted = mutableSetOf<String>()

    /** What the refresh route does. */
    var onRefresh: suspend MockRequestHandleScope.(String) -> HttpResponseData = { tokens(issue()) }

    /** What the delete route does once the caller is authenticated. */
    var onDelete: MockRequestHandleScope.() -> HttpResponseData = { respond("", HttpStatusCode.NoContent) }

    /** What the sign-out-everywhere route does once the caller is authenticated. */
    var onSignOutAll: MockRequestHandleScope.() -> HttpResponseData = { respond("", HttpStatusCode.NoContent) }

    /** What the provider list answers: the JSON of the identities. */
    var providersJson: String =
        """{"providers":[{"provider":"google","key":"google:1","linkedAt":"2026-10-01T09:00:00Z","removable":true}]}"""

    /** What removing a provider does once the caller is authenticated; it receives the name as sent in the path. */
    var onRemoveProvider: MockRequestHandleScope.(String) -> HttpResponseData = {
        respond("", HttpStatusCode.NoContent)
    }

    /** Whether the sign-in route refuses with the module's sign-in refusal. */
    var refuseSignIn = false

    /** What the sign-out route does. */
    var onSignOut: MockRequestHandleScope.() -> HttpResponseData = { respond("", HttpStatusCode.NoContent) }

    /** The number of calls to [path]. */
    fun calls(path: String): Int = log.toList().count { entry -> entry.endsWith(" /auth$path") }

    /** Issues a pair and starts accepting its access token. */
    fun issue(authTime: Instant = clock.now(), refreshToken: Boolean = true): AccountTokens {
        issued++
        val now = clock.now()
        val access =
            jwt(
                mapOf(
                    "sub" to "\"account-1\"",
                    "preferred_username" to "\"malcolm\"",
                    "roles" to "[\"USER\"]",
                    "sid" to "\"family-1\"",
                    "ver" to "1",
                    "auth_time" to authTime.epochSeconds.toString(),
                    "iat" to now.epochSeconds.toString(),
                    "exp" to (now.epochSeconds + lifetime).toString(),
                    "jti" to "\"token-$issued\"",
                )
            )
        accepted += access

        return AccountTokens(access, if (refreshToken) "refresh-$issued" else null, lifetime)
    }

    /** A mock engine serving this server; each client gets its own, all sharing the state above. */
    fun engine(): MockEngine = MockEngine { request -> serve(request) }

    private suspend fun MockRequestHandleScope.serve(request: HttpRequestData): HttpResponseData {
        val path = request.url.encodedPath
        val key = "${request.method.value} $path"
        val body = (request.body as? TextContent)?.text.orEmpty()

        log += key
        if (path.endsWith(AccountRoutes.REFRESH)) {
            refreshTimes += clock.now()
        }
        bodies[path] = body
        lastHeaders[key] = request.headers

        val route = path.removePrefix("/auth")

        return when (route) {
            AccountRoutes.SIGN_IN ->
                if (refuseSignIn) problem(HttpStatusCode.Unauthorized, "sign_in_refused") else tokens(issue())
            AccountRoutes.REFRESH -> onRefresh(this, body)
            AccountRoutes.SIGN_OUT -> onSignOut(this)
            AccountRoutes.REGISTER,
            AccountRoutes.EMAIL_VERIFY,
            AccountRoutes.EMAIL_RESEND,
            AccountRoutes.PASSWORD_FORGOT,
            AccountRoutes.PASSWORD_RESET,
            AccountRoutes.EMAIL_CHANGE_REPORT -> respond("", HttpStatusCode.NoContent)

            else -> authenticated(request, route)
        }
    }

    private fun MockRequestHandleScope.authenticated(request: HttpRequestData, route: String): HttpResponseData {
        val presented = request.headers[HttpHeaders.Authorization].orEmpty().removePrefix("Bearer ")

        if (presented !in accepted) {
            return problem(HttpStatusCode.Unauthorized, "sign_in_refused")
        }

        return when (route) {
            AccountRoutes.ACCOUNT ->
                if (request.method.value == "DELETE") {
                    onDelete(this)
                } else {
                    respond(
                        """{"id":"account-1","username":"malcolm","email":"m@example.com","emailVerified":true,""" +
                            """"passwordSet":true,"roles":["USER"]}""",
                        HttpStatusCode.OK,
                        headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
                    )
                }

            AccountRoutes.PROVIDERS ->
                respond(
                    providersJson,
                    HttpStatusCode.OK,
                    headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
                )

            AccountRoutes.SIGN_OUT_ALL -> onSignOutAll(this)
            AccountRoutes.REAUTHENTICATE -> tokens(issue(refreshToken = false))
            AccountRoutes.PASSWORD_CHANGE,
            AccountRoutes.PASSWORD_SET -> tokens(issue())
            else ->
                if (request.method.value == "DELETE" && route.startsWith(PROVIDERS_PREFIX)) {
                    onRemoveProvider(this, route.removePrefix(PROVIDERS_PREFIX))
                } else {
                    respond("", HttpStatusCode.NoContent)
                }
        }
    }

    private companion object {

        const val PROVIDERS_PREFIX = "/account/providers/"
    }
}

/** A session over [server], with a transport per client the way an application builds one. */
internal fun sessionOn(
    server: FakeAccountServer,
    store: KmpTokenStore = InMemoryTokenStore(),
    clock: Clock = Clock.System,
    listener: SessionEndedListener? = null,
    cookieSession: Boolean = false,
    skew: Duration = 60.seconds,
    language: String? = null,
    logins: LoginKeeper? = null,
): AccountSession {
    val urls = mapOf(AccountClient.DEFAULT_SERVICE to BASE_URL)

    fun client(credentials: KmpClientCredentials?): AccountClient =
        AccountClient(
            KtorClientTransport(kmpHttpClient(server.engine(), credentials = credentials), urls),
            acceptLanguage = { language },
        )

    return AccountSession(
        client(null),
        { credentials -> client(credentials) },
        store,
        skew,
        clock,
        listener,
        cookieSession,
        logins,
    )
}

/** A token as the stores hold it. */
internal fun held(access: String, refresh: String?, expiresAt: Instant?): KmpToken =
    KmpToken(access, refresh, expiresAt)
