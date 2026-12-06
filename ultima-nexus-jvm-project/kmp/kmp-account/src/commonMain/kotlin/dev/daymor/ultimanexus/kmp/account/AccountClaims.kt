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

import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Instant
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull

/**
 * What the access token says about the signed-in account, read for display and for deciding what to offer.
 *
 * **Read, not verified.** The client holds no signing key and checks no signature, so these claims decide what a screen
 * shows and never what a person may do: the server verifies the token on every call and is the only authority. A
 * tampered token changes a label on the device that tampered with it and nothing else.
 *
 * ```kotlin
 * val claims = AccountClaims.parse(accessToken)
 * if (claims?.hasRole("ADMIN") == true) showAdminEntry()
 * ```
 *
 * @property accountId the account id (`sub`), which never changes when the username does.
 * @property username the username (`preferred_username`), for display only.
 * @property roles the roles (`roles`).
 * @property sessionId the sign-in the token belongs to (`sid`).
 * @property tokenVersion the session generation (`ver`).
 * @property authenticatedAt when the person last proved a password (`auth_time`); a refresh does not advance it.
 * @property issuedAt when the token was issued (`iat`).
 * @property expiresAt when the token expires (`exp`).
 */
public data class AccountClaims(
    val accountId: String,
    val username: String? = null,
    val roles: Set<String> = emptySet(),
    val sessionId: String? = null,
    val tokenVersion: Long? = null,
    val authenticatedAt: Instant? = null,
    val issuedAt: Instant? = null,
    val expiresAt: Instant? = null,
) {

    /**
     * Whether the account holds [role].
     *
     * @param role the role, spelled as the server spells it.
     * @return `true` when the token lists it.
     */
    public fun hasRole(role: String): Boolean = role in roles

    /**
     * Whether the person proved a password within [window], which is when the server will accept a sensitive action
     * without asking again.
     *
     * @param window how recent the proof must be.
     * @param clock the clock to read the current instant from.
     * @return `false` when the token carries no authentication time.
     */
    public fun authenticatedWithin(window: Duration, clock: Clock = Clock.System): Boolean =
        authenticatedAt?.let { proved -> clock.now() - proved <= window } ?: false

    /** Holds the parser. */
    public companion object {

        /** The longest access token read; anything longer is not one the server issues. */
        public const val MAX_TOKEN_LENGTH: Int = 8192

        private const val SEGMENTS = 3

        // The last second of the year 9999: a larger claim is not a date, and Instant refuses to hold it.
        private const val LAST_YEAR_9999 = 253_402_300_799L

        private val json = Json

        /**
         * Reads the claims of a signed JWT without verifying it.
         *
         * @param token the access token.
         * @return the claims, or `null` when the token is not a compact JWS, is longer than [MAX_TOKEN_LENGTH], holds
         *   no JSON object payload or names no subject.
         */
        @OptIn(ExperimentalEncodingApi::class)
        public fun parse(token: String): AccountClaims? {
            if (token.length > MAX_TOKEN_LENGTH) {
                return null
            }
            val segments = token.split('.')

            if (segments.size != SEGMENTS) {
                return null
            }
            val payload =
                try {
                    val text = Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT_OPTIONAL).decode(segments[1])

                    json.parseToJsonElement(text.decodeToString()) as? JsonObject
                } catch (_: IllegalArgumentException) {
                    null
                } catch (_: SerializationException) {
                    null
                } ?: return null

            fun text(name: String): String? = (payload[name] as? JsonPrimitive)?.contentOrNull

            fun number(name: String): Long? = (payload[name] as? JsonPrimitive)?.longOrNull

            fun instant(name: String): Instant? =
                number(name)
                    ?.takeIf { seconds -> seconds in 0..LAST_YEAR_9999 }
                    ?.let { seconds -> Instant.fromEpochSeconds(seconds) }

            val subject = text("sub")?.takeIf { it.isNotBlank() } ?: return null

            return AccountClaims(
                accountId = subject,
                username = text("preferred_username"),
                roles =
                    (payload["roles"] as? JsonArray)
                        ?.mapNotNull { element -> (element as? JsonPrimitive)?.contentOrNull }
                        ?.toSet()
                        .orEmpty(),
                sessionId = text("sid"),
                tokenVersion = number("ver"),
                authenticatedAt = instant("auth_time"),
                issuedAt = instant("iat"),
                expiresAt = instant("exp"),
            )
        }
    }
}
