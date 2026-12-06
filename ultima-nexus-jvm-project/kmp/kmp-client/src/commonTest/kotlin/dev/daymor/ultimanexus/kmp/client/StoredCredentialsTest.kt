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

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.test.fail
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest

/** Tests that a stored credential is reused, renewed and gated correctly. */
class StoredCredentialsTest {

    private companion object {

        /** The credential a first sign-in yields. */
        private val FIRST = KmpToken("first")

        /** The credential a renewal yields. */
        private val SECOND = KmpToken("second")

        /** The reason a gated read shows. */
        private const val REASON = "Unlock"
    }

    private class CountingGate(private val available: Boolean, private val confirms: Boolean) : KmpBiometricGate {

        var prompts = 0

        override suspend fun isAvailable(): Boolean = available

        override suspend fun confirm(reason: String): Boolean {
            prompts++

            return confirms
        }
    }

    @Test
    fun shouldSignInOnceAndReuseTheStoredTokenAfterwards() = runTest {
        var signIns = 0
        val credentials =
            StoredTokenCredentials(InMemoryTokenStore()) {
                signIns++
                FIRST
            }

        assertEquals(FIRST, credentials.current())
        assertEquals(FIRST, credentials.current())
        assertEquals(1, signIns, "a stored token must not be re-obtained")
    }

    @Test
    fun shouldSignInAgainWhenTheServerRejectedTheStoredToken() = runTest {
        val tokens = ArrayDeque(listOf(FIRST, SECOND))
        val store = InMemoryTokenStore()
        val credentials = StoredTokenCredentials(store) { tokens.removeFirstOrNull() }

        assertEquals(FIRST, credentials.current())

        assertEquals(SECOND, credentials.refreshed(FIRST))
        assertEquals(SECOND, store.read(), "the renewed token replaces the rejected one")
    }

    @Test
    fun shouldHoldNoTokenWhenTheRenewalFailed() = runTest {
        val store = InMemoryTokenStore()
        store.write(FIRST)
        val credentials = StoredTokenCredentials(store) { null }

        assertNull(credentials.refreshed(FIRST))
        assertNull(store.read(), "a rejected token must not be handed back after a failed renewal")
    }

    @Test
    fun shouldReleaseTheTokenOnlyWhenTheGateConfirms() = runTest {
        val gate = CountingGate(available = true, confirms = true)
        val store = BiometricTokenStore(InMemoryTokenStore(), gate, REASON)
        store.write(FIRST)

        assertEquals(FIRST, store.read())
        assertEquals(1, gate.prompts)
    }

    @Test
    fun shouldWithholdTheTokenWhenTheGateIsRefused() = runTest {
        val gate = CountingGate(available = true, confirms = false)
        val store = BiometricTokenStore(InMemoryTokenStore(), gate, REASON)
        store.write(FIRST)

        assertNull(store.read())
        assertEquals(1, gate.prompts)
    }

    @Test
    fun shouldNotPromptToStoreOrForgetATokenOnlyToReadOne() = runTest {
        val gate = CountingGate(available = true, confirms = true)
        val store = BiometricTokenStore(InMemoryTokenStore(), gate, REASON)

        store.write(FIRST)
        store.clear()

        assertEquals(0, gate.prompts, "signing in and signing out must not require a confirmation")
    }

    @Test
    fun shouldReadStraightThroughOnADeviceThatCannotPrompt() = runTest {
        val gate = CountingGate(available = false, confirms = false)
        val store = BiometricTokenStore(InMemoryTokenStore(), gate, REASON)
        store.write(FIRST)

        assertEquals(FIRST, store.read(), "a device with no enrolled biometric is still usable")
        assertTrue(gate.prompts == 0)
    }

    private class FixedClock(var instant: Instant) : Clock {

        override fun now(): Instant = instant
    }

    @Test
    fun shouldReportATokenStaleOnlyOnceItIsInsideTheSkewWindow() {
        val clock = FixedClock(Instant.fromEpochSeconds(1_000))
        val token = KmpToken("t", expiresAt = Instant.fromEpochSeconds(1_000 + 600))

        assertFalse(token.isStale(60.seconds, clock), "ten minutes of life left is not stale")

        clock.instant = Instant.fromEpochSeconds(1_000 + 600 - 30)

        assertTrue(token.isStale(60.seconds, clock), "inside the skew window the token is stale")
    }

    @Test
    fun shouldNeverReportATokenWithNoExpiryAsStale() {
        val clock = FixedClock(Instant.fromEpochSeconds(1_000))

        assertFalse(KmpToken("t").isStale(60.seconds, clock), "an undated token can only be tested by being used")
    }

    @Test
    fun shouldRenewADatedTokenBeforeHandingItOut() = runTest {
        val clock = FixedClock(Instant.fromEpochSeconds(1_000))
        val dated = KmpToken("dated", "refresh", Instant.fromEpochSeconds(1_000 + 30))
        val fresh = KmpToken("fresh", "refresh", Instant.fromEpochSeconds(1_000 + 900))
        val store = InMemoryTokenStore()
        store.write(dated)
        var renewals = 0
        val credentials =
            StoredTokenCredentials(
                store = store,
                signIn = { fail("a renewable token must not force a full sign-in") },
                renew = {
                    renewals++
                    fresh
                },
                clock = clock,
            )

        assertEquals(fresh, credentials.current(), "a token inside the skew window is replaced, not returned")
        assertEquals(1, renewals)
        assertEquals(fresh, store.read(), "the replacement is stored")

        assertEquals(fresh, credentials.current())
        assertEquals(1, renewals, "a token with life left is not renewed again")
    }

    @Test
    fun shouldRenewOnceWhenSeveralCallersFindTheSameDatedToken() = runTest {
        val clock = FixedClock(Instant.fromEpochSeconds(1_000))
        val store = InMemoryTokenStore()
        store.write(KmpToken("dated", "refresh", Instant.fromEpochSeconds(1_000 + 10)))
        var renewals = 0
        val credentials =
            StoredTokenCredentials(
                store = store,
                signIn = { fail("a renewable token must not force a full sign-in") },
                renew = {
                    renewals++
                    KmpToken("fresh-" + renewals, "refresh", clock.instant + 15.minutes)
                },
                clock = clock,
            )

        val obtained = List(5) { credentials.current() }

        assertEquals(1, renewals, "callers that waited take the token the renewal produced")
        assertTrue(obtained.all { token -> token == obtained.first() }, "every caller gets the same token")
    }

    @Test
    fun shouldSignInWhenTheRenewalOfADatedTokenFails() = runTest {
        val clock = FixedClock(Instant.fromEpochSeconds(1_000))
        val store = InMemoryTokenStore()
        store.write(KmpToken("dated", "refresh", Instant.fromEpochSeconds(1_000 + 10)))
        val signedIn = KmpToken("signed-in", null, Instant.fromEpochSeconds(1_000 + 900))
        val credentials = StoredTokenCredentials(store = store, signIn = { signedIn }, renew = { null }, clock = clock)

        assertEquals(signedIn, credentials.current(), "a refresh that fails falls back to signing in")
        assertEquals(signedIn, store.read())
    }

    @Test
    fun shouldNotRenewTwiceWhenTwoCallsRaceIntoTheSameRejection() = runTest {
        val store = InMemoryTokenStore()
        store.write(FIRST)
        var renewals = 0
        val credentials =
            StoredTokenCredentials(
                store = store,
                signIn = { fail("a renewable token must not force a full sign-in") },
                renew = {
                    renewals++
                    SECOND
                },
            )

        assertEquals(SECOND, credentials.refreshed(FIRST))
        assertEquals(SECOND, credentials.refreshed(FIRST), "the second caller is given what the first obtained")
        assertEquals(1, renewals, "one rejection renews once")
    }

    @Test
    fun shouldKeepTheTokenWhenTheRenewalCouldNotReachTheServer() = runTest {
        val store = InMemoryTokenStore()
        store.write(FIRST)
        val credentials = StoredTokenCredentials(store = store, renew = { error("offline") }, signIn = { null })

        assertFailsWith<IllegalStateException> { credentials.refreshed(FIRST) }

        assertEquals(FIRST, store.read(), "a renewal that failed to run must not cost the session")
    }

    @Test
    fun shouldClearTheTokenWhenTheRenewalOfADatedTokenIsRefused() = runTest {
        val clock = FixedClock(Instant.fromEpochSeconds(1_000))
        val store = InMemoryTokenStore()
        store.write(KmpToken("dated", "refresh", Instant.fromEpochSeconds(1_000 + 10)))
        val credentials = StoredTokenCredentials(store = store, signIn = { null }, renew = { null }, clock = clock)

        assertNull(credentials.current())
        assertNull(store.read(), "a refused renewal must not leave the spent token to be presented again")
    }

    @Test
    fun shouldLetASignOutWinOverARenewalInFlight() = runTest {
        val renewing = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val store = InMemoryTokenStore()
        store.write(FIRST)
        val credentials =
            StoredTokenCredentials(
                store = store,
                signIn = { null },
                renew = {
                    renewing.complete(Unit)
                    release.await()
                    SECOND
                },
            )

        val renewal = async { credentials.refreshed(FIRST) }
        renewing.await()
        val signOut = async { credentials.forget() }
        release.complete(Unit)
        renewal.await()
        signOut.await()

        assertNull(store.read(), "the person who signed out must stay signed out")
    }

    @Test
    fun shouldHandAnAmendmentTheTokenARenewalInFlightObtained() = runTest {
        val renewing = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val store = InMemoryTokenStore()
        store.write(FIRST)
        val credentials =
            StoredTokenCredentials(
                store = store,
                signIn = { null },
                renew = {
                    renewing.complete(Unit)
                    release.await()
                    SECOND
                },
            )

        val renewal = async { credentials.refreshed(FIRST) }
        renewing.await()
        var seen: KmpToken? = null
        val amendment = async {
            credentials.amend { held -> KmpToken("amended", held?.accessToken).also { seen = held } }
        }
        release.complete(Unit)
        renewal.await()
        amendment.await()

        assertEquals(SECOND, seen, "the amendment must build on the renewed token, not the spent one")
        assertEquals("amended", store.read()?.accessToken)
    }

    @Test
    fun shouldNotPrintTheTokensOfAToken() {
        val printed = KmpToken("secret-access", "secret-refresh").toString()

        assertFalse(printed.contains("secret"), printed)
    }
}
