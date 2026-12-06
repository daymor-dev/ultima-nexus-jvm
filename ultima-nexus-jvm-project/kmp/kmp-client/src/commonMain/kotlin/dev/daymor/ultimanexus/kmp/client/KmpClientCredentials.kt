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

import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/**
 * Where a generated client gets its credential.
 *
 * A generated client never names a token: it describes a call, and the transport decides what travels with it. That
 * split is what lets the same generated code run against a secured and an unsecured backend, and what keeps a
 * credential out of code that is regenerated on every build.
 *
 * The application implements this because only the application knows how a token is obtained and where it is kept — a
 * login screen, a keychain, an identity provider's SDK. Both members suspend so an implementation is free to read
 * encrypted storage or call an authorisation server.
 *
 * ```kotlin
 * class StoredCredentials(private val storage: TokenStorage) : KmpClientCredentials {
 *
 *     override suspend fun current(): KmpToken? = storage.read()
 *
 *     override suspend fun refreshed(expired: KmpToken): KmpToken? =
 *         expired.refreshToken?.let { storage.exchange(it) }
 * }
 * ```
 */
public interface KmpClientCredentials {

    /**
     * Whether [current] may answer differently from one request to the next without a `401` in between.
     *
     * The client otherwise asks for the credential once and sends that until the server rejects it, which saves a
     * storage read per request and is right for a credential that changes only by expiring. It is wrong for one that is
     * replaced from outside while the client lives — a sign-out followed by a sign-in as somebody else, a token renewed
     * in the background: the client would go on sending the replaced one. Such a source answers `true` and is asked
     * before every request, so it should answer from memory.
     */
    public val isDynamic: Boolean
        get() = false

    /**
     * The credential to send, or `null` when there is none yet.
     *
     * Returning `null` sends the request unauthenticated, which is what an application wants before its first sign-in:
     * the call reaches the server and comes back `401`, rather than failing locally on a missing token.
     *
     * @return the current credential, or `null` when unauthenticated.
     */
    public suspend fun current(): KmpToken?

    /**
     * A replacement for a credential the server has just rejected.
     *
     * Called after a `401`, once per expiry however many calls raced into it. Returning `null` reports that the session
     * is over and no retry is possible — the original `401` then surfaces to the caller, which is the signal an
     * application turns into a sign-in prompt.
     *
     * @param expired the credential the server rejected.
     * @return the replacement, or `null` when the session cannot be renewed.
     */
    public suspend fun refreshed(expired: KmpToken): KmpToken? = null
}

/**
 * A bearer credential, with the refresh token that can replace it.
 *
 * @property accessToken the token sent on each request.
 * @property refreshToken the token that obtains a replacement, when the authorisation server issues one.
 * @property expiresAt when the token stops being accepted, when the authorisation server says. `null` when it does not,
 *   in which case expiry is discovered only by being refused.
 */
public data class KmpToken(val accessToken: String, val refreshToken: String? = null, val expiresAt: Instant? = null) {

    /**
     * Whether this token is at or past [expiresAt], allowing for [skew].
     *
     * A token that expires while in flight is indistinguishable from one that was never valid, so a caller renews
     * slightly early rather than at the boundary. An unknown expiry is never stale: a token the server never dated can
     * only be tested by using it.
     *
     * @param skew how long before [expiresAt] to start reporting staleness.
     * @param clock the clock to read the current instant from.
     * @return `true` when the token should be replaced before use.
     */
    public fun isStale(skew: Duration = DEFAULT_SKEW, clock: Clock = Clock.System): Boolean =
        expiresAt?.let { expiry -> clock.now() + skew >= expiry } ?: false

    /**
     * Names the expiry and nothing else: the tokens are secrets, and a data class prints every property, so a token
     * logged by accident would otherwise put a working credential into the log.
     */
    override fun toString(): String = "KmpToken[expiresAt=$expiresAt]"

    /** Holds the default renewal margin. */
    public companion object {

        /**
         * How long before expiry a token is treated as stale by default.
         *
         * Long enough to cover a slow renewal and a clock a little out of step with the server's, short enough that it
         * does not discard most of the life of a short-lived token.
         */
        public val DEFAULT_SKEW: Duration = 60.seconds
    }
}
