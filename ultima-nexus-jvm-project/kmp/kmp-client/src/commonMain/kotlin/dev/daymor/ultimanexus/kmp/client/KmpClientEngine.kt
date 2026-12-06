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

import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.auth.Auth
import io.ktor.client.plugins.auth.providers.BearerTokens
import io.ktor.client.plugins.auth.providers.bearer
import io.ktor.client.plugins.logging.LogLevel
import io.ktor.client.plugins.logging.Logger
import io.ktor.client.plugins.logging.Logging
import io.ktor.client.statement.HttpResponse
import io.ktor.http.HttpHeaders
import io.ktor.util.AttributeKey

/**
 * Builds the [HttpClient] a [KtorClientTransport] runs on.
 *
 * Authentication is configured here rather than left to each application because the hard part is not attaching a
 * header — it is the `401` cycle around it. Ktor's `Auth` plugin refreshes once however many calls raced into the same
 * expiry, then retries each of them with the new token; a header attached by hand gets the common case right and that
 * one wrong.
 *
 * The application supplies only [KmpClientCredentials]: where a token comes from and how it is renewed. Everything
 * about *when* it travels stays here. The credential is recorded on the client too, so a [KtorClientTransport] built on
 * it attaches the same credential to a request it only resolves for a player or an image view to fetch — the one place
 * the application names it is here.
 *
 * ```kotlin
 * val transport = KtorClientTransport(
 *     httpClient = kmpHttpClient(OkHttp, credentials = StoredCredentials(storage)),
 *     baseUrls = mapOf("default" to "https://api.example.com"),
 * )
 * ```
 *
 * @param engine the platform engine — OkHttp on Android, Darwin on iOS, CIO on the JVM.
 * @param credentials where the credential comes from, or `null` for an unsecured backend.
 * @param logger where request and response lines go, or `null` to log nothing.
 * @param logLevel how much of each call is logged.
 * @param timeouts how long every call waits before reporting a timeout; a service given its own through
 *   [KtorClientTransport]'s `serviceTimeouts` overrides them for its calls.
 * @param configure applied last, so an application can add its own plugins.
 * @return the configured client.
 */
public fun kmpHttpClient(
    engine: HttpClientEngine,
    credentials: KmpClientCredentials? = null,
    logger: KmpClientLogger? = null,
    logLevel: KmpClientLogLevel = KmpClientLogLevel.HEADERS,
    timeouts: KmpClientTimeouts = KmpClientTimeouts(),
    configure: HttpClientConfig<*>.() -> Unit = {},
): HttpClient =
    HttpClient(engine) {
            install(HttpTimeout) { applyTimeouts(timeouts) }
            credentials?.let { source -> installBearer(source) }
            logger?.let { sink -> installLogging(sink, logLevel) }
            configure()
        }
        .also { client -> credentials?.let { source -> client.attributes.put(KmpCredentialsKey, source) } }

/** Where [kmpHttpClient] records the credential a client authenticates with, for requests it only resolves. */
internal val KmpCredentialsKey: AttributeKey<KmpClientCredentials> =
    AttributeKey("dev.daymor.ultimanexus.kmp.client.credentials")

// The token is sent up front rather than only after a 401. Waiting costs an extra
// round trip on every call to a backend that is known to be secured, and the framework's
// own REST layer answers an anonymous request with 401 rather than a challenge the
// plugin could react to.
private fun HttpClientConfig<*>.installBearer(credentials: KmpClientCredentials) {

    // Ktor's BearerTokens carries no expiry, so a token that made the round trip through it would
    // come back undated and never be renewed early again. The framework token last handed out is
    // kept here and matched by access token, so refreshed() is given the dated original.
    var issued: KmpToken? = null

    install(Auth) {
        bearer {
            cacheTokens = !credentials.isDynamic
            loadTokens { credentials.current()?.also { token -> issued = token }?.toKtor() }
            refreshTokens {
                // RFC 9470: the token is good, the person must authenticate again. Renewing it would rotate the
                // refresh token for nothing and still be refused, so the same token goes back out once and the
                // refusal reaches the caller, who can ask for the password.
                if (response.asksForFresherAuthentication()) {
                    return@refreshTokens oldTokens
                }
                // The token the server refused is the one this request carried, which is not necessarily the one
                // Ktor last loaded: a source that changes between requests may have moved on since.
                val rejected = response.call.request.headers[HttpHeaders.Authorization]?.removePrefix(SCHEME)
                val expired =
                    issued.matching(rejected)
                        ?: rejected?.let { token -> KmpToken(token, oldTokens?.refreshToken) }
                        ?: oldTokens?.toFramework()

                expired?.let { dated -> credentials.refreshed(dated) }?.also { token -> issued = token }?.toKtor()
            }
            sendWithoutRequest { true }
        }
    }
}

private fun HttpClientConfig<*>.installLogging(sink: KmpClientLogger, level: KmpClientLogLevel) {

    install(Logging) {
        logger =
            object : Logger {
                override fun log(message: String) = sink.log(message)
            }
        this.level = level.toKtor()
    }
}

private fun HttpResponse.asksForFresherAuthentication(): Boolean =
    headers.getAll(HttpHeaders.WWWAuthenticate).orEmpty().any { challenge -> STEP_UP_ERROR in challenge }

/** The RFC 9470 error a resource server answers when the authentication is too old for the action. */
private const val STEP_UP_ERROR = "insufficient_user_authentication"

private fun KmpToken.toKtor(): BearerTokens = BearerTokens(accessToken, refreshToken)

private fun BearerTokens.toFramework(): KmpToken = KmpToken(accessToken, refreshToken)

private fun KmpToken?.matching(sent: String?): KmpToken? = this?.takeIf { held -> held.accessToken == sent }

/** The scheme a bearer credential travels under in the `Authorization` header. */
private const val SCHEME = "Bearer "

private fun KmpClientLogLevel.toKtor(): LogLevel =
    when (this) {
        KmpClientLogLevel.NONE -> LogLevel.NONE
        KmpClientLogLevel.INFO -> LogLevel.INFO
        KmpClientLogLevel.HEADERS -> LogLevel.HEADERS
        KmpClientLogLevel.BODY -> LogLevel.ALL
    }
