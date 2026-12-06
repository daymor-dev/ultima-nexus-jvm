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
import dev.daymor.ultimanexus.kmp.client.KmpClientException
import dev.daymor.ultimanexus.kmp.client.KmpFailure
import dev.daymor.ultimanexus.kmp.client.KmpFailureKind
import dev.daymor.ultimanexus.kmp.client.KmpToken
import dev.daymor.ultimanexus.kmp.client.KmpTokenStore
import dev.daymor.ultimanexus.kmp.client.StoredTokenCredentials
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * A person's session with the account server: the tokens, their renewal, and the moment they end.
 *
 * It is the one place that holds the tokens. Sign-in, sign-out, a changed password and a re-authentication all pass
 * through it, so none can leave the device holding a refresh token the server has since spent. Renewal is serialised
 * with them: any number of requests that meet an expired access token cause one refresh, and a sign-out that lands
 * while a refresh is on the wire stays a sign-out. A refresh the server refuses ends the session once, whoever noticed
 * first; a refresh that merely could not reach the server costs nothing, and the tokens are kept for the next try.
 *
 * Build the routes it needs on two transports: [anonymous] on one with no credentials, for the routes that issue them,
 * and the `authenticated` function on one built with the credentials it is given, for the rest. The second must not be
 * the first: a refresh sent through a client that waits on the credentials waits on itself.
 *
 * ```kotlin
 * val session = AccountSession(
 *     anonymous = AccountClient(KtorClientTransport(kmpHttpClient(engine()), urls)),
 *     authenticated = { credentials ->
 *         AccountClient(KtorClientTransport(kmpHttpClient(engine(), credentials = credentials), urls))
 *     },
 *     store = platformTokenStore(),
 *     listener = { reason -> navigator.toSignIn(reason) },
 * )
 * session.restore()
 * session.keepRenewed(applicationScope)
 * ```
 *
 * @param anonymous the routes that need no access token: sign-in, refresh, sign-out.
 * @param authenticated builds the routes of a signed-in caller on a transport that sends the given credentials.
 * @param store where the tokens are kept between launches. Renewal in the background reads it, so use one that can be
 *   read without asking the person to confirm each time.
 * @param skew how long before expiry an access token is renewed; keep it well under the access lifetime, or every call
 *   renews.
 * @param clock the clock expiry is judged against.
 * @param listener told once when the session ends.
 * @param cookieSession `true` on a browser, where the server keeps the refresh token in an `HttpOnly` cookie: a refresh
 *   is then sent with no token and the browser attaches the cookie.
 * @param logins offered every login the server accepted (sign-in, registration, reset, password change), so the
 *   platform's password manager can keep it; `null` offers nothing. Called only after the server's acceptance.
 */
public class AccountSession(
    private val anonymous: AccountClient,
    authenticated: (KmpClientCredentials) -> AccountClient,
    private val store: KmpTokenStore = InMemoryTokenStore(),
    private val skew: Duration = KmpToken.DEFAULT_SKEW,
    private val clock: Clock = Clock.System,
    private val listener: SessionEndedListener? = null,
    private val cookieSession: Boolean = false,
    private val logins: LoginKeeper? = null,
) {

    private val mutableState = MutableStateFlow<AccountSessionState>(AccountSessionState.Unknown)

    private val latest = MutableStateFlow<KmpToken?>(null)

    private val pendingEnd = MutableStateFlow<SessionEndReason?>(null)

    private val stored =
        StoredTokenCredentials(
            store = store,
            renew = { expired -> renew(expired) },
            skew = skew,
            clock = clock,
            signIn = { null },
        )

    /**
     * The credentials to build an authenticated Ktor client with.
     *
     * Renews the access token ahead of its expiry and again after a `401`, and tells the [listener] when a renewal ends
     * the session. Dynamic: the session changes under a client that lives longer than one sign-in, so the client asks
     * before every request, and the answer comes from memory while the access token is fresh.
     */
    public val credentials: KmpClientCredentials =
        object : KmpClientCredentials {

            override val isDynamic: Boolean = true

            override suspend fun current(): KmpToken? {
                val held = latest.value

                return if (held != null && !held.isStale(skew, clock)) held else announcing { stored.current() }
            }

            override suspend fun refreshed(expired: KmpToken): KmpToken? = announcing { stored.refreshed(expired) }
        }

    /** The routes of a signed-in caller, on the transport built with [credentials]. */
    public val account: AccountClient = authenticated(credentials)

    /** Whether anyone is signed in; the value an application's gate observes. */
    public val state: StateFlow<AccountSessionState> = mutableState.asStateFlow()

    /** What the access token says about the signed-in account, or `null` when nobody is signed in. */
    public val claims: AccountClaims?
        get() = (mutableState.value as? AccountSessionState.SignedIn)?.claims

    /**
     * Finds out whether a session from an earlier launch is still good.
     *
     * Renews the held access token when it is due. A refresh the server refuses leaves the state signed out and tells
     * the listener. A refresh that could not reach the server leaves the person signed in on the tokens held, so an
     * application opens offline; the next call that reaches the server learns the truth. On a browser it asks the
     * server to continue the session its cookie holds.
     *
     * @return the state after the attempt.
     */
    public suspend fun restore(): AccountSessionState {
        val held = store.read()

        if (held == null) {
            restoreFromCookie()
        } else {
            restoreHeld(held)
        }
        announce()

        return mutableState.value
    }

    /**
     * Signs in with a username and a password.
     *
     * @param username the username.
     * @param password the password.
     * @return what the new access token says about the account.
     * @throws IllegalStateException when somebody is signed in: sign out first, or that session is orphaned on the
     *   server until it expires.
     */
    public suspend fun signIn(username: String, password: String): AccountClaims {
        check(mutableState.value !is AccountSessionState.SignedIn) { "Sign out before signing in again." }

        val claims = install(anonymous.signIn(username, password), keepRefreshToken = false)

        offer(username, password)

        return claims
    }

    /**
     * Registers an account. The server mails a confirmation code; nobody is signed in.
     *
     * The login is offered to the password manager once the server accepted the registration, so the browser or phone
     * offers to save it with the form still on screen.
     *
     * @param username the username.
     * @param email the address.
     * @param password the password.
     */
    public suspend fun register(username: String, email: String, password: String) {
        account.register(username, email, password)
        offer(username, password)
    }

    /**
     * Sets a new password with the mailed code. It signs nobody in and ends every session of the account.
     *
     * @param code the mailed code.
     * @param newPassword the new password.
     * @param username the account's username when the screen knows it, so the password manager can update the saved
     *   entry; a reset screen reached from a mailed link usually does not, and then nothing is offered.
     */
    public suspend fun resetPassword(code: String, newPassword: String, username: String? = null) {
        account.resetPassword(code, newPassword)
        offer(username, newPassword)
    }

    /**
     * Takes over tokens this session did not issue itself: the pair a federated sign-in callback answered, or the pair
     * a provider step-up produced.
     *
     * The tokens are checked before anything is stored, and a refused call leaves the session as it was: the access
     * token must be readable, with a subject, not already expired, with a lifetime that exceeds the renewal skew and
     * does not exceed one day; the refresh token must be present and not blank, unless this session is a browser one,
     * where the refresh token lives in a cookie. The change is made under the lock renewals take, so it neither
     * overwrites nor is overwritten by a renewal in flight. It stores the pair, signs the session in and lets the
     * renewal loop see the new expiry; it does not tell the session-ended listener, because no session ended. When
     * another account is signed in the call is refused, because replacing it would orphan that session on the server:
     * sign out first. Tokens of the account already signed in replace its own, which is what a step-up needs.
     *
     * @param tokens the pair to take over; it is never printed or logged.
     * @return what the access token says about the account.
     * @throws IllegalArgumentException when the tokens are malformed, expired or have an unusable lifetime.
     * @throws IllegalStateException when a different account is signed in.
     */
    public suspend fun adopt(tokens: AccountTokens): AccountClaims {
        val claims = AccountClaims.parse(tokens.accessToken)

        require(claims != null) { "The access token is not one this client can read." }
        require(claims.expiresAt == null || claims.expiresAt > clock.now()) { "The access token has expired." }
        require(tokens.expiresInSeconds.seconds in (skew + 1.seconds)..MAX_ADOPTED_LIFETIME) {
            "The access token lifetime must exceed the renewal skew and not exceed $MAX_ADOPTED_LIFETIME."
        }
        require(tokens.refreshToken == null && cookieSession || !tokens.refreshToken.isNullOrBlank()) {
            "The refresh token is missing."
        }

        return install(tokens, keepRefreshToken = false, sameAccountOnly = true)
    }

    /**
     * Proves the password again, for the actions the server allows only after a recent sign-in. The refresh token is
     * kept; the access token is replaced by one whose authentication time is now.
     *
     * @param password the password in force.
     * @return the claims of the new access token.
     */
    public suspend fun reauthenticate(password: String): AccountClaims =
        install(account.reauthenticate(password), keepRefreshToken = true)

    /**
     * Changes the password. The server ends every other session and answers a fresh pair for this device.
     *
     * @param currentPassword the password in force.
     * @param code the code mailed by [AccountClient.requestPasswordChangeCode].
     * @param newPassword the new password.
     * @return the claims of the new access token.
     */
    public suspend fun changePassword(currentPassword: String, code: String, newPassword: String): AccountClaims {
        val claims = install(account.changePassword(currentPassword, code, newPassword), keepRefreshToken = false)

        offer(claims.username, newPassword)

        return claims
    }

    /**
     * Gives an account made by a federated sign-in its first password. The server ends every other session and answers
     * a fresh pair for this device.
     *
     * @param newPassword the password.
     * @return the claims of the new access token.
     */
    public suspend fun setFirstPassword(newPassword: String): AccountClaims {
        val claims = install(account.setFirstPassword(newPassword), keepRefreshToken = false)

        offer(claims.username, newPassword)

        return claims
    }

    /**
     * Removes a provider from the account. The server wants a recent sign-in: with a [password] a stale one is answered
     * by [reauthenticate] and one more try; without it the refusal ([AccountRefusal.STEP_UP_REQUIRED]) is raised, and
     * an account that has no password steps up through its provider and [adopt]s the tokens that returns.
     *
     * @param provider the provider's name as listed by [AccountClient.providers].
     * @param password the password in force, or `null` to rely on a recent sign-in.
     */
    public suspend fun removeProvider(provider: String, password: String? = null) {
        try {
            account.removeProvider(provider)
        } catch (refused: KmpClientException) {
            if (password == null || refused.accountRefusal() != AccountRefusal.STEP_UP_REQUIRED) {
                throw refused
            }
            reauthenticate(password)
            account.removeProvider(provider)
        }
    }

    /**
     * Signs out of this device.
     *
     * The device is signed out before the server is asked to end the session, so a server that cannot be reached cannot
     * keep the person signed in; its failure is then raised, and the session stays valid on the server until it
     * expires.
     */
    public suspend fun signOut() {
        stored.forget()
        val last = latest.value
        finish(SessionEndReason.SIGNED_OUT)

        try {
            if (cookieSession || last?.refreshToken != null) {
                anonymous.signOut(last?.refreshToken)
            }
        } finally {
            announce()
        }
    }

    /**
     * Ends every session of the account, this device's included. The device is signed out only once the server has
     * confirmed.
     */
    public suspend fun signOutEverywhere() {
        account.signOutEverywhere()
        endLocally(SessionEndReason.SIGNED_OUT_EVERYWHERE)
    }

    /**
     * Deletes the account and signs out. The server wants a recent sign-in: a refusal with
     * [AccountRefusal.STEP_UP_REQUIRED] is answered by [reauthenticate] and a second call.
     */
    public suspend fun deleteAccount() {
        account.deleteAccount()
        endLocally(SessionEndReason.ACCOUNT_DELETED)
    }

    /**
     * Renews the access token shortly before it expires, for as long as [scope] lives, so no request has to wait for
     * the refresh.
     *
     * Waits while nobody is signed in. A renewal that fails to reach the server is tried again after a wait that
     * doubles from [retryDelay] up to [maxRetryDelay]; a renewal the server refuses ends the session, and the loop
     * waits for the next sign-in. Request-driven renewal still applies, and shares the one serialised refresh with this
     * loop.
     *
     * @param scope owns the loop; cancel it to stop.
     * @param retryDelay the first wait after a failed renewal.
     * @param maxRetryDelay the longest wait between tries.
     * @return the loop's job.
     */
    public fun keepRenewed(
        scope: CoroutineScope,
        retryDelay: Duration = DEFAULT_RETRY_DELAY,
        maxRetryDelay: Duration = DEFAULT_MAX_RETRY_DELAY,
    ): Job {
        require(retryDelay.isPositive() && maxRetryDelay >= retryDelay) {
            "retryDelay must be positive and no longer than maxRetryDelay."
        }

        return scope.launch {
            var failures = 0

            while (true) {
                val signedIn = state.first { current -> current is AccountSessionState.SignedIn }
                val due = (signedIn as AccountSessionState.SignedIn).accessExpiresAt - skew - clock.now()

                // After a failure the wait is the backoff alone: the token is already due, and the floor that stops an
                // early timer from spinning would add a second to every retry.
                delay(if (failures == 0) due.coerceAtLeast(MIN_WAIT) else backoff(failures, retryDelay, maxRetryDelay))

                try {
                    credentials.current()
                    failures = 0
                } catch (_: KmpClientException) {
                    failures++
                }
            }
        }
    }

    // The renewal StoredTokenCredentials runs under its lock. Returning null reports the session over; throwing keeps
    // the tokens, because a refresh token that could not be presented is as good as before.
    private suspend fun renew(expired: KmpToken): KmpToken? {
        if (mutableState.value is AccountSessionState.SignedOut) {
            return null
        }

        if (expired.refreshToken == null && !cookieSession) {
            finish(SessionEndReason.EXPIRED)

            return null
        }

        val tokens =
            try {
                anonymous.refresh(expired.refreshToken)
            } catch (refused: KmpClientException) {
                if (refused.status != UNAUTHORIZED) {
                    throw refused
                }
                finish(SessionEndReason.REFRESH_REFUSED)

                return null
            }
        val signedIn = describe(tokens)
        val token = KmpToken(tokens.accessToken, tokens.refreshToken, signedIn.accessExpiresAt)

        publish(token, signedIn)

        return token
    }

    // A password manager that is missing, locked or refusing must not fail a sign-in the server accepted, so a failure
    // of the keeper ends here; a cancellation is the caller's and passes through.
    private suspend fun offer(username: String?, password: String) {
        val keeper = logins
        val name = username?.trim().orEmpty()

        if (keeper == null || name.isEmpty() || password.isEmpty()) {
            return
        }
        try {
            keeper.remember(StoredLogin(name, password))
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (ignored: Exception) {
            return
        }
    }

    private suspend fun install(
        tokens: AccountTokens,
        keepRefreshToken: Boolean,
        sameAccountOnly: Boolean = false,
    ): AccountClaims {
        val signedIn = describe(tokens)
        val token =
            stored.amend { held ->
                if (sameAccountOnly) {
                    val heldAccount = held?.let { token -> AccountClaims.parse(token.accessToken)?.accountId }

                    check(heldAccount == null || heldAccount == signedIn.claims.accountId) {
                        "Another account is signed in: sign out before adopting tokens of a different one."
                    }
                }
                KmpToken(
                    tokens.accessToken,
                    if (keepRefreshToken) held?.refreshToken else tokens.refreshToken,
                    signedIn.accessExpiresAt,
                )
            }

        publish(token, signedIn)

        return signedIn.claims
    }

    private fun describe(tokens: AccountTokens): AccountSessionState.SignedIn {
        val lifetime = tokens.expiresInSeconds.seconds
        val claims = AccountClaims.parse(tokens.accessToken)

        if (claims == null || lifetime <= skew) {
            throw KmpClientException(
                "The account server issued a token this client cannot use: " +
                    if (claims == null) "its claims are unreadable." else "its lifetime does not exceed the skew.",
                KmpFailure(KmpFailureKind.SERVER_ERROR, "Unusable access token."),
            )
        }

        return AccountSessionState.SignedIn(claims, clock.now() + lifetime)
    }

    private fun publish(token: KmpToken, signedIn: AccountSessionState.SignedIn) {
        latest.value = token
        mutableState.value = signedIn
    }

    private fun finish(reason: SessionEndReason) {
        latest.value = null
        mutableState.value = AccountSessionState.SignedOut(reason)
        pendingEnd.value = reason
    }

    private suspend fun endLocally(reason: SessionEndReason) {
        stored.forget()
        finish(reason)
        announce()
    }

    // Delivered outside the lock that serialises renewals, so a listener may sign in again at once, and shielded from
    // cancellation, so a session that ended is never left unannounced.
    private suspend fun announce() {
        val reason = pendingEnd.getAndUpdate { null } ?: return

        withContext(NonCancellable) { listener?.sessionEnded(reason) }
    }

    private suspend fun <T> announcing(call: suspend () -> T): T =
        try {
            call()
        } finally {
            announce()
        }

    private suspend fun restoreFromCookie() {
        if (!cookieSession) {
            mutableState.value = AccountSessionState.SignedOut()

            return
        }
        val tokens =
            try {
                anonymous.refresh(null)
            } catch (refused: KmpClientException) {
                if (refused.status != UNAUTHORIZED) {
                    throw refused
                }
                mutableState.value = AccountSessionState.SignedOut()

                return
            }

        install(tokens, keepRefreshToken = false)
    }

    private suspend fun restoreHeld(held: KmpToken) {
        val current =
            try {
                stored.current()
            } catch (unreachable: KmpClientException) {
                if (!unreachable.failure.retryable) {
                    throw unreachable
                }
                held
            }

        if (current == null) {
            if (mutableState.value is AccountSessionState.Unknown) {
                mutableState.value = AccountSessionState.SignedOut()
            }

            return
        }
        val claims = AccountClaims.parse(current.accessToken)

        if (claims == null) {
            stored.forget()
            finish(SessionEndReason.EXPIRED)

            return
        }

        publish(current, AccountSessionState.SignedIn(claims, current.expiresAt ?: claims.expiresAt ?: clock.now()))
    }

    private fun backoff(failures: Int, first: Duration, cap: Duration): Duration =
        minOf(first * (1 shl (failures - 1).coerceAtMost(MAX_DOUBLINGS)), cap)

    /** Holds the defaults. */
    public companion object {

        /** The wait after the first failed renewal. */
        public val DEFAULT_RETRY_DELAY: Duration = 5.seconds

        /** The longest wait between failed renewals. */
        public val DEFAULT_MAX_RETRY_DELAY: Duration = 1.minutes

        // A renewal due now must still wait a moment, or a timer that fires early would spin.
        private val MIN_WAIT: Duration = 1.seconds

        private const val MAX_DOUBLINGS = 10

        // A longer access lifetime would leave a stolen token usable far beyond anything the server issues.
        private val MAX_ADOPTED_LIFETIME: Duration = 1.days

        private const val UNAUTHORIZED = 401
    }
}
