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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Where a credential is kept between launches.
 *
 * A token that lives only in memory is obtained again on every cold start, which for a password-based sign-in means
 * keeping the password on the device — the thing worth avoiding. Persisting the token instead lets the password be
 * forgotten after the first sign-in.
 *
 * Implementations are expected to hold the token somewhere the platform protects: the Android Keystore, the iOS
 * keychain, an OS credential store. The contract says nothing about that, because it differs on every target and an
 * application may reasonably choose a stricter one than the framework's default.
 *
 * ```kotlin
 * val credentials = StoredTokenCredentials(store = platformTokenStore(), signIn = ::signIn)
 * ```
 */
public interface KmpTokenStore {

    /**
     * The stored credential, or `null` when none is held.
     *
     * @return the credential, or `null`.
     */
    public suspend fun read(): KmpToken?

    /**
     * Stores [token], replacing whatever was held.
     *
     * @param token the credential to keep.
     */
    public suspend fun write(token: KmpToken)

    /** Forgets the stored credential. */
    public suspend fun clear()
}

/**
 * Credentials backed by a [KmpTokenStore], signing in only when it is empty.
 *
 * The ordinary shape for an application that signs in once and keeps the token: [current] returns what is stored, and
 * [signIn] runs only on the first launch or after the server has rejected what was held.
 *
 * A rejected token is cleared before a new sign-in, so a stale one is never handed back if that sign-in fails.
 *
 * **A dated token is replaced before it is handed out.** Waiting for a `401` is enough for a request this client sends,
 * because the transport retries it — but not for one it merely resolves. A URL resolved for a media player, an image
 * view or a download manager is fetched later, by a component that has no refresh path and reports only that the fetch
 * failed; handing it a credential already inside its last [KmpToken.DEFAULT_SKEW] loses the session for as long as that
 * component keeps using it. So [current] renews a stale token rather than returning it, and only a token with no
 * [KmpToken.expiresAt] is handed out untested.
 *
 * Renewal is serialised: several screens asking at once produce one sign-in, and the ones that waited get the token it
 * obtained rather than each starting another.
 *
 * @property store where the token is kept.
 * @property renew exchanges a dated token for a replacement without a full sign-in — a refresh-token call. Defaults to
 *   having none, in which case a dated token is replaced by signing in again.
 * @property skew how long before expiry a held token is renewed.
 * @property clock the clock staleness is judged against.
 * @property signIn obtains a fresh token, or `null` when it cannot. Last so the common case reads as
 *   `StoredTokenCredentials(store) { signIn() }`.
 */
public class StoredTokenCredentials(
    private val store: KmpTokenStore,
    private val renew: suspend (KmpToken) -> KmpToken? = { null },
    private val skew: Duration = KmpToken.DEFAULT_SKEW,
    private val clock: Clock = Clock.System,
    private val signIn: suspend () -> KmpToken?,
) : KmpClientCredentials {

    private val gate = Mutex()

    override suspend fun current(): KmpToken? {
        val held = store.read() ?: return gate.withLock { store.read() ?: obtain() }

        if (!held.isStale(skew, clock)) {
            return held
        }

        return gate.withLock {
            // Re-read inside the lock: a caller that waited here was very likely waiting for the
            // renewal that just finished, and renewing again would discard a token that is fresh.
            val latest = store.read()

            if (latest != null && !latest.isStale(skew, clock)) latest else replace(held)
        }
    }

    override suspend fun refreshed(expired: KmpToken): KmpToken? =
        gate.withLock {
            val latest = store.read()

            // A token the server has just refused is only replaced once, however many calls raced
            // into the same 401: whoever arrives second finds a token that is no longer the
            // rejected one and sends that instead.
            if (latest != null && latest.accessToken != expired.accessToken) latest else replace(latest ?: expired)
        }

    /**
     * Changes the held credential, waiting for a renewal in flight to finish first.
     *
     * Writing through the store directly would race that renewal, which writes what it obtained when it ends: the
     * credential this call stored could be overwritten by a token the server has since superseded, or built from a
     * refresh token the renewal has since spent. Taking the same lock the renewals take makes [change] see the latest
     * credential and makes the later of the two writes the one that stays.
     *
     * @param change receives the credential held now, or `null`, and returns the one to keep.
     * @return the credential kept.
     */
    public suspend fun amend(change: (KmpToken?) -> KmpToken): KmpToken =
        gate.withLock { change(store.read()).also { token -> store.write(token) } }

    /**
     * Forgets the held credential, waiting for a renewal in flight to finish first.
     *
     * Clearing the store directly races that renewal in the worst way: a sign-out that lands while a renewal is on the
     * wire is undone when the renewal writes its result, and the person who signed out is signed in again. Taking the
     * same lock the renewals take makes the clear the last word.
     */
    public suspend fun forget() {
        gate.withLock { store.clear() }
    }

    // The held token is replaced only by a successful renewal or sign-in, and cleared only when
    // both report that the session is over. Clearing first would lose the session to a renewal
    // that merely could not reach the server: the refresh token it needs lives in that token.
    private suspend fun replace(dated: KmpToken): KmpToken? {
        val replacement = renew(dated) ?: signIn()

        if (replacement == null) {
            store.clear()
        } else {
            store.write(replacement)
        }

        return replacement
    }

    private suspend fun obtain(): KmpToken? = signIn()?.also { token -> store.write(token) }
}

/**
 * A store holding the token in memory only.
 *
 * The default when no platform store is configured, and the right choice for a short-lived process — a desktop tool, a
 * test. A mobile application should supply a persistent one, or it signs in again on every cold start.
 */
public class InMemoryTokenStore : KmpTokenStore {

    private var held: KmpToken? = null

    override suspend fun read(): KmpToken? = held

    override suspend fun write(token: KmpToken) {

        held = token
    }

    override suspend fun clear() {

        held = null
    }
}
