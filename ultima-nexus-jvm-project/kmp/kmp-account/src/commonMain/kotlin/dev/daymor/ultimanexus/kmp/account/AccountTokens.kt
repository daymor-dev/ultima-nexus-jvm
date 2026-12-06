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

import kotlin.time.Instant
import kotlinx.serialization.Serializable

/**
 * The tokens an account route issues.
 *
 * A native client receives both tokens. A browser receives the access token only, because its refresh token travels in
 * an `HttpOnly` cookie that its scripts cannot read; [refreshToken] is then `null`, which is the whole of the
 * difference the client has to know about. A re-authentication answers an access token only on every target.
 *
 * Printing it names the lifetime and nothing else, so a log line cannot carry a working credential.
 *
 * ```kotlin
 * val tokens = AccountTokens("access", "refresh", expiresInSeconds = 900)
 * ```
 *
 * @property accessToken the short-lived signed token sent with each request.
 * @property refreshToken the single-use token that renews it, or `null` when the server keeps it in a cookie.
 * @property expiresInSeconds how long the access token stays valid.
 * @property tokenType always `Bearer`.
 */
@Serializable
public class AccountTokens(
    public val accessToken: String,
    public val refreshToken: String? = null,
    public val expiresInSeconds: Long,
    public val tokenType: String = "Bearer",
) {

    override fun equals(other: Any?): Boolean =
        other is AccountTokens &&
            accessToken == other.accessToken &&
            refreshToken == other.refreshToken &&
            expiresInSeconds == other.expiresInSeconds &&
            tokenType == other.tokenType

    override fun hashCode(): Int = listOf(accessToken, refreshToken, expiresInSeconds, tokenType).hashCode()

    override fun toString(): String = "AccountTokens[expiresInSeconds=$expiresInSeconds]"
}

/**
 * The signed-in account as the server describes it.
 *
 * The providers the account signs in with are not part of it: [AccountClient.providers] lists them with their dates and
 * whether each can be removed.
 *
 * ```kotlin
 * val profile = session.account.profile()
 * ```
 *
 * @property id the account id, which is the `sub` claim of its tokens.
 * @property username the username.
 * @property email the address in force, or `null` when the account has none.
 * @property emailVerified whether the address was confirmed.
 * @property passwordSet whether the account has a password; an account made by a federated sign-in may have none.
 * @property roles the roles the account holds.
 * @property pendingEmail the address a change was requested for and whose confirmation code has not been entered, or
 *   `null`. It survives a restart, so a screen can ask for the code again; [AccountClient.confirmEmailChange] completes
 *   it. Cleared once the code is entered, replaced when another change is requested, gone when the code expires.
 */
@Serializable
public data class AccountProfile(
    val id: String,
    val username: String,
    val email: String? = null,
    val emailVerified: Boolean = false,
    val passwordSet: Boolean = false,
    val roles: Set<String> = emptySet(),
    val pendingEmail: PendingEmail? = null,
) {

    /**
     * Whether the account has no address at all, as an account made by a federated sign-in without a verified address
     * is (the server must opt in to those). It gets no mail and has no password-reset path, and a mail-dependent call
     * is refused with `email_required`; offer [AccountClient.requestEmailChange] to add one.
     */
    public val emailless: Boolean
        get() = email == null
}

/**
 * An address a change was requested for and the moment its code stops working.
 *
 * ```kotlin
 * val waiting = profile.pendingEmail?.address
 * ```
 *
 * @property address the address the code was mailed to.
 * @property expiresAt when the code stops working, as an ISO-8601 instant in UTC (kept as text so a newer server's
 *   format cannot break decoding); read it as [expiry].
 */
@Serializable
public data class PendingEmail(val address: String, val expiresAt: String) {

    /** [expiresAt] as an instant, or `null` when it cannot be read. */
    public val expiry: Instant?
        get() = instantOrNull(expiresAt)
}

/**
 * One identity an account signs in with at a provider.
 *
 * ```kotlin
 * val removable = session.account.providers().filter { link -> link.removable }
 * ```
 *
 * @property provider the provider's name, the one [AccountClient.removeProvider] takes.
 * @property key the identity's key: the provider and the provider's subject.
 * @property linkedAt when the identity was linked, as an ISO-8601 instant in UTC; read it as [linkedInstant].
 * @property removable whether removing the provider now leaves the account another way to sign in: a password, or a
 *   link to a different provider. The server decides again when the removal arrives.
 */
@Serializable
public data class ConnectedProvider(
    val provider: String,
    val key: String,
    val linkedAt: String,
    val removable: Boolean,
) {

    /** [linkedAt] as an instant, or `null` when it cannot be read. */
    public val linkedInstant: Instant?
        get() = instantOrNull(linkedAt)
}

internal fun instantOrNull(text: String): Instant? =
    try {
        Instant.parse(text)
    } catch (_: IllegalArgumentException) {
        null
    }
