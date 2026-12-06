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

/**
 * Why a session ended.
 *
 * ```kotlin
 * if (reason == SessionEndReason.REFRESH_REFUSED) showMessage("Your session has ended. Please sign in again.")
 * ```
 */
public enum class SessionEndReason {

    /** The server refused the refresh token: it was spent, expired or revoked, or the account's sessions were ended. */
    REFRESH_REFUSED,

    /** The access token expired and the client holds nothing to renew it with. */
    EXPIRED,

    /** The person signed out on this device. */
    SIGNED_OUT,

    /** The person ended every session of the account. */
    SIGNED_OUT_EVERYWHERE,

    /** The account was deleted. */
    ACCOUNT_DELETED,
}

/**
 * Whether anyone is signed in, as the application's gate should read it.
 *
 * ```kotlin
 * when (val state = session.state.value) {
 *     AccountSessionState.Unknown -> showSplash()
 *     is AccountSessionState.SignedOut -> showSignIn(state.reason)
 *     is AccountSessionState.SignedIn -> showApp(state.claims)
 * }
 * ```
 */
public sealed interface AccountSessionState {

    /** The session was not restored yet: nothing is known, and a gate should wait rather than show a sign-in. */
    public data object Unknown : AccountSessionState

    /**
     * Nobody is signed in.
     *
     * @property reason why the session ended, or `null` when there was none to end.
     */
    public data class SignedOut(val reason: SessionEndReason? = null) : AccountSessionState

    /**
     * Somebody is signed in.
     *
     * @property claims what the access token says about them; read, not verified.
     * @property accessExpiresAt when the access token the client holds stops being accepted.
     */
    public data class SignedIn(val claims: AccountClaims, val accessExpiresAt: Instant) : AccountSessionState
}

/**
 * Told once when a session ends, wherever it ends: a refresh the server refused, a sign-out, a deletion.
 *
 * Called outside the lock that serialises renewals, after [AccountSession.state] already reads signed out, so it may
 * navigate to a sign-in screen or sign in again straight away. It is called on whichever coroutine finished the
 * session, so it must not assume a thread.
 *
 * ```kotlin
 * val listener = SessionEndedListener { reason -> navigator.toSignIn(reason) }
 * ```
 */
public fun interface SessionEndedListener {

    /**
     * The session ended.
     *
     * @param reason why.
     */
    public suspend fun sessionEnded(reason: SessionEndReason)
}
