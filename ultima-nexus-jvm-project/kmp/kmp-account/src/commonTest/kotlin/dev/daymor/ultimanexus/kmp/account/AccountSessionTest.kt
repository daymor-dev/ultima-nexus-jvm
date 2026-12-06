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
import dev.daymor.ultimanexus.kmp.client.KmpClientException
import dev.daymor.ultimanexus.kmp.client.KmpFailureKind
import dev.daymor.ultimanexus.kmp.client.KmpToken
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

/**
 * Tests the session the client keeps: sign-in, renewal that races, refusals that end it, and the hook that says so.
 *
 * Every test runs against a stand-in server that accepts only the access tokens it issued, so a client that sends a
 * stale token, renews twice or keeps a spent refresh token fails here rather than in front of a person.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AccountSessionTest {

    private class Offline : RuntimeException("connection refused")

    private val ended = mutableListOf<SessionEndReason>()

    private val listener = SessionEndedListener { reason -> ended += reason }

    @Test
    fun shouldHoldTheTokensAndReadTheClaimsAfterSignIn() = runTest {
        val server = FakeAccountServer()
        val store = InMemoryTokenStore()
        val session = sessionOn(server, store)

        val claims = session.signIn("malcolm", "pw")

        assertEquals("account-1", claims.accountId)
        assertEquals("malcolm", claims.username)
        assertEquals(setOf("USER"), claims.roles)
        assertEquals("refresh-1", store.read()?.refreshToken)
        assertEquals(claims, session.claims)
        assertIs<AccountSessionState.SignedIn>(session.state.value)
    }

    @Test
    fun shouldRefuseASecondSignInWhileSomebodyIsSignedIn() = runTest {
        val session = sessionOn(FakeAccountServer())
        session.signIn("malcolm", "pw")

        assertFailsWith<IllegalStateException> { session.signIn("someone", "pw") }
    }

    @Test
    fun shouldAuthenticateTheRoutesOfASignedInCaller() = runTest {
        val session = sessionOn(FakeAccountServer())
        session.signIn("malcolm", "pw")

        val profile = session.account.profile()

        assertEquals("malcolm", profile.username)
        assertNull(profile.pendingEmail)
    }

    @Test
    fun shouldRenewOnceWhenSeveralCallsMeetTheSameExpiredToken() = runTest {
        val server = FakeAccountServer()
        val session = sessionOn(server)
        session.signIn("malcolm", "pw")
        server.accepted.clear()

        val profiles = List(5) { async { session.account.profile() } }.awaitAll()

        assertEquals(5, profiles.size)
        assertEquals(1, server.calls("/refresh"), "racing 401s are answered by one refresh")
    }

    @Test
    fun shouldEndTheSessionOnceWhenTheServerRefusesTheRefreshToken() = runTest {
        val server = FakeAccountServer()
        val store = InMemoryTokenStore()
        val session = sessionOn(server, store, listener = listener)
        session.signIn("malcolm", "pw")
        server.accepted.clear()
        server.onRefresh = { problem(HttpStatusCode.Unauthorized, "refresh_refused") }

        val failures =
            List(5) { async { assertFailsWith<KmpClientException> { session.account.profile() } } }.awaitAll()

        assertTrue(failures.all { failure -> failure.status == 401 })
        assertEquals(listOf(SessionEndReason.REFRESH_REFUSED), ended, "however many calls noticed, the hook runs once")
        assertEquals(1, server.calls("/refresh"), "a refused refresh token is not presented again")
        assertNull(store.read(), "a spent refresh token must not stay on the device")
        assertEquals(AccountSessionState.SignedOut(SessionEndReason.REFRESH_REFUSED), session.state.value)
    }

    @Test
    fun shouldKeepTheSessionWhenARefreshCouldNotReachTheServer() = runTest {
        val server = FakeAccountServer()
        val store = InMemoryTokenStore()
        val session = sessionOn(server, store, listener = listener)
        session.signIn("malcolm", "pw")
        server.accepted.clear()
        server.onRefresh = { throw Offline() }

        val failure = assertFailsWith<KmpClientException> { session.account.profile() }

        assertEquals(KmpFailureKind.OFFLINE, failure.failure.kind)
        assertEquals("refresh-1", store.read()?.refreshToken, "an unreachable server must not cost the session")
        assertTrue(ended.isEmpty())
        assertIs<AccountSessionState.SignedIn>(session.state.value)

        server.onRefresh = { tokens(server.issue()) }

        assertEquals("malcolm", session.account.profile().username)
        assertEquals("refresh-2", store.read()?.refreshToken)
    }

    @Test
    fun shouldLetTheHookSignInAgainAtOnce() = runTest {
        val server = FakeAccountServer()
        val holder = arrayOfNulls<AccountSession>(1)
        val session =
            sessionOn(
                server,
                listener =
                    SessionEndedListener { reason ->
                        ended += reason
                        holder[0]?.signIn("malcolm", "pw")
                    },
            )
        holder[0] = session
        session.signIn("malcolm", "pw")
        server.accepted.clear()
        server.onRefresh = { problem(HttpStatusCode.Unauthorized, "refresh_refused") }

        assertFailsWith<KmpClientException> { session.account.profile() }

        assertEquals(listOf(SessionEndReason.REFRESH_REFUSED), ended)
        assertIs<AccountSessionState.SignedIn>(session.state.value)
    }

    @Test
    fun shouldSendTheTokenOfTheCurrentSignInNotOfAnEarlierOne() = runTest {
        val server = FakeAccountServer()
        val store = InMemoryTokenStore()
        val session = sessionOn(server, store)
        session.signIn("malcolm", "pw")
        session.account.profile()
        session.signOut()
        session.signIn("someone-else", "pw")

        session.account.profile()

        val current = assertNotNull(store.read()).accessToken
        assertEquals("Bearer $current", server.lastHeaders["GET /auth/account"]?.get(HttpHeaders.Authorization))
    }

    @Test
    fun shouldSignOutThisDeviceAndEndTheServerSession() = runTest {
        val server = FakeAccountServer()
        val store = InMemoryTokenStore()
        val session = sessionOn(server, store, listener = listener)
        session.signIn("malcolm", "pw")

        session.signOut()

        assertEquals("""{"refreshToken":"refresh-1"}""", server.bodies["/auth/sign-out"])
        assertNull(store.read())
        assertEquals(AccountSessionState.SignedOut(SessionEndReason.SIGNED_OUT), session.state.value)
        assertEquals(listOf(SessionEndReason.SIGNED_OUT), ended)
        assertNull(session.claims)
    }

    @Test
    fun shouldSignOutThisDeviceEvenWhenTheServerCannotBeAsked() = runTest {
        val server = FakeAccountServer()
        val store = InMemoryTokenStore()
        val session = sessionOn(server, store, listener = listener)
        session.signIn("malcolm", "pw")
        server.onSignOut = { respond("", HttpStatusCode.ServiceUnavailable) }

        assertFailsWith<KmpClientException> { session.signOut() }

        assertNull(store.read(), "the device is signed out whatever the server said")
        assertEquals(listOf(SessionEndReason.SIGNED_OUT), ended)
    }

    @Test
    fun shouldStaySignedOutWhenARenewalWasOnTheWireDuringTheSignOut() = runTest {
        val server = FakeAccountServer()
        val store = InMemoryTokenStore()
        val session = sessionOn(server, store)
        session.signIn("malcolm", "pw")
        server.accepted.clear()
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        server.onRefresh = {
            started.complete(Unit)
            release.await()
            tokens(server.issue())
        }

        val call = async { runCatching { session.account.profile() } }
        started.await()
        val signOut = async { session.signOut() }
        release.complete(Unit)
        call.await()
        signOut.await()

        assertNull(store.read(), "a sign-out must not be undone by the renewal it overlapped")
        assertIs<AccountSessionState.SignedOut>(session.state.value)
    }

    @Test
    fun shouldStoreTheFreshPairWhenThePasswordChanges() = runTest {
        val server = FakeAccountServer()
        val store = InMemoryTokenStore()
        val session = sessionOn(server, store)
        session.signIn("malcolm", "pw")

        session.changePassword("old", "code", "new")

        assertEquals("refresh-2", store.read()?.refreshToken, "the refresh token the server replaced is not kept")
    }

    @Test
    fun shouldStoreTheFreshPairWhenAFirstPasswordIsSet() = runTest {
        val server = FakeAccountServer()
        val store = InMemoryTokenStore()
        val session = sessionOn(server, store)
        session.signIn("malcolm", "pw")

        session.setFirstPassword("new")

        assertEquals("refresh-2", store.read()?.refreshToken)
    }

    @Test
    fun shouldKeepTheRefreshTokenWhenOnlyTheAccessTokenIsReissued() = runTest {
        val server = FakeAccountServer()
        val store = InMemoryTokenStore()
        val session = sessionOn(server, store)
        session.signIn("malcolm", "pw")
        val before = assertNotNull(store.read())

        session.reauthenticate("pw")

        val after = assertNotNull(store.read())
        assertEquals("refresh-1", after.refreshToken, "a re-authentication issues no refresh token")
        assertTrue(after.accessToken != before.accessToken)
        assertEquals("""{"password":"pw"}""", server.bodies["/auth/reauthenticate"])
    }

    @Test
    fun shouldAskForThePasswordWithoutRenewingWhenTheServerDemandsAFresherSignIn() = runTest {
        val server = FakeAccountServer()
        val store = InMemoryTokenStore()
        val session = sessionOn(server, store, listener = listener)
        session.signIn("malcolm", "pw")
        server.onDelete = {
            problem(
                HttpStatusCode.Unauthorized,
                "insufficient_user_authentication",
                "Bearer error=\"insufficient_user_authentication\", max_age=300",
            )
        }

        val refusal = assertFailsWith<KmpClientException> { session.deleteAccount() }

        assertEquals(AccountRefusal.STEP_UP_REQUIRED, refusal.accountRefusal())
        assertEquals(0, server.calls("/refresh"), "a step-up refusal must not rotate the refresh token")
        assertIs<AccountSessionState.SignedIn>(session.state.value)

        session.reauthenticate("pw")
        server.onDelete = { respond("", HttpStatusCode.NoContent) }
        session.deleteAccount()

        assertNull(store.read())
        assertEquals(listOf(SessionEndReason.ACCOUNT_DELETED), ended)
    }

    @Test
    fun shouldEndEverySessionOnlyOnceTheServerConfirmed() = runTest {
        val server = FakeAccountServer()
        val store = InMemoryTokenStore()
        val session = sessionOn(server, store, listener = listener)
        session.signIn("malcolm", "pw")
        server.onSignOutAll = { respond("", HttpStatusCode.ServiceUnavailable) }

        assertFailsWith<KmpClientException> { session.signOutEverywhere() }

        assertIs<AccountSessionState.SignedIn>(session.state.value)
        assertNotNull(store.read())
        assertTrue(ended.isEmpty())

        server.onSignOutAll = { respond("", HttpStatusCode.NoContent) }
        session.signOutEverywhere()

        assertNull(store.read())
        assertEquals(listOf(SessionEndReason.SIGNED_OUT_EVERYWHERE), ended)
    }

    @Test
    fun shouldRefuseATokenWhoseLifetimeDoesNotExceedTheSkew() = runTest {
        val server = FakeAccountServer()
        server.lifetime = 30
        val store = InMemoryTokenStore()
        val session = sessionOn(server, store)

        assertFailsWith<KmpClientException> { session.signIn("malcolm", "pw") }

        assertNull(store.read(), "a token that is stale on arrival would be renewed on every call")
        assertEquals(AccountSessionState.Unknown, session.state.value)
    }

    // --- providers ---

    @Test
    fun shouldListAndRemoveProvidersThroughTheSignedInRoutes() = runTest {
        val server = FakeAccountServer()
        val session = sessionOn(server)
        session.signIn("malcolm", "pw")
        val removed = mutableListOf<String>()
        server.onRemoveProvider = { name ->
            removed += name
            respond("", HttpStatusCode.NoContent)
        }

        val providers = session.account.providers()
        session.removeProvider("google")

        assertEquals(listOf("google"), providers.map { link -> link.provider })
        assertEquals(listOf("google"), removed)
        assertIs<AccountSessionState.SignedIn>(session.state.value)
    }

    @Test
    fun shouldRaiseTheStepUpRefusalWhenNoPasswordIsGiven() = runTest {
        val server = FakeAccountServer()
        val session = sessionOn(server)
        session.signIn("malcolm", "pw")
        server.onRemoveProvider = {
            problem(
                HttpStatusCode.Unauthorized,
                "insufficient_user_authentication",
                "Bearer error=\"insufficient_user_authentication\", max_age=300",
            )
        }

        val refusal = assertFailsWith<KmpClientException> { session.removeProvider("google") }

        assertEquals(AccountRefusal.STEP_UP_REQUIRED, refusal.accountRefusal())
        assertEquals(0, server.calls("/reauthenticate"), "the session does not guess a password")
        assertEquals(0, server.calls("/refresh"), "a step-up refusal must not rotate the refresh token")
    }

    @Test
    fun shouldReauthenticateOnceAndRetryWhenThePasswordIsGiven() = runTest {
        val server = FakeAccountServer()
        val store = InMemoryTokenStore()
        val session = sessionOn(server, store)
        session.signIn("malcolm", "pw")
        val removed = mutableListOf<String>()
        // The transport sends a step-up refusal's request once more with the same token, so the stale sign-in is
        // refused for as long as the password has not been proved, however many times it is asked.
        server.onRemoveProvider = { name ->
            if (server.calls("/reauthenticate") == 0) {
                problem(
                    HttpStatusCode.Unauthorized,
                    "insufficient_user_authentication",
                    "Bearer error=\"insufficient_user_authentication\", max_age=300",
                )
            } else {
                removed += name
                respond("", HttpStatusCode.NoContent)
            }
        }

        session.removeProvider("google", password = "pw")

        assertEquals(listOf("google"), removed, "removed once, after the password was proved")
        assertEquals(1, server.calls("/reauthenticate"))
        assertEquals("""{"password":"pw"}""", server.bodies["/auth/reauthenticate"])
        assertEquals("refresh-1", store.read()?.refreshToken, "a re-authentication keeps the refresh token")
    }

    @Test
    fun shouldNotReauthenticateForARefusalThatIsNotAStepUp() = runTest {
        val server = FakeAccountServer()
        val session = sessionOn(server)
        session.signIn("malcolm", "pw")
        server.onRemoveProvider = { problem(HttpStatusCode.Conflict, "last_sign_in_method") }

        val refusal = assertFailsWith<KmpClientException> { session.removeProvider("google", password = "pw") }

        assertEquals(AccountRefusal.LAST_SIGN_IN_METHOD, refusal.accountRefusal())
        assertEquals(0, server.calls("/reauthenticate"))
    }

    // --- adopt ---

    private fun foreignTokens(
        subject: String = "account-1",
        lifetime: Long = 900,
        expiresIn: Long = lifetime,
        refresh: String? = "adopted-refresh",
    ): AccountTokens {
        val exp = Clock.System.now().epochSeconds + expiresIn
        val access = jwt(mapOf("sub" to "\"$subject\"", "exp" to exp.toString(), "jti" to "\"foreign\""))

        return AccountTokens(access, refresh, lifetime)
    }

    @Test
    fun shouldStoreAndSignInTheTokensOfAFederatedCallbackWithoutTellingTheHook() = runTest {
        val server = FakeAccountServer()
        val store = InMemoryTokenStore()
        val session = sessionOn(server, store, listener = listener)
        session.restore()
        ended.clear()
        val tokens = foreignTokens()

        val claims = session.adopt(tokens)

        assertEquals("account-1", claims.accountId)
        assertEquals(claims, session.claims)
        val signedIn = assertIs<AccountSessionState.SignedIn>(session.state.value)
        assertTrue(signedIn.accessExpiresAt > Clock.System.now())
        assertEquals(tokens.accessToken, store.read()?.accessToken)
        assertEquals("adopted-refresh", store.read()?.refreshToken)
        assertTrue(ended.isEmpty(), "adopting ends no session")
        assertEquals(0, server.calls("/refresh"))
    }

    @Test
    fun shouldRefuseMalformedTokensAndLeaveThePreviousSessionUntouched() = runTest {
        val server = FakeAccountServer()
        val store = InMemoryTokenStore()
        val session = sessionOn(server, store, listener = listener)
        session.signIn("malcolm", "pw")
        val before = assertNotNull(store.read())
        val stateBefore = session.state.value

        for (access in listOf("", "   ", "not-a-jwt", "a.b.c", jwt(mapOf("name" to "\"x\"")))) {
            assertFailsWith<IllegalArgumentException> { session.adopt(AccountTokens(access, "r", 900)) }
        }

        assertEquals(before, store.read(), "a refused adopt stores nothing")
        assertEquals(stateBefore, session.state.value)
        assertTrue(ended.isEmpty())
    }

    @Test
    fun shouldRefuseAnExpiredAccessToken() = runTest {
        val store = InMemoryTokenStore()
        val session = sessionOn(FakeAccountServer(), store)
        session.restore()

        assertFailsWith<IllegalArgumentException> { session.adopt(foreignTokens(expiresIn = -10)) }

        assertNull(store.read())
        assertIs<AccountSessionState.SignedOut>(session.state.value)
    }

    @Test
    fun shouldRefuseALifetimeThatIsNotSane() = runTest {
        val store = InMemoryTokenStore()
        val session = sessionOn(FakeAccountServer(), store)
        session.restore()

        assertFailsWith<IllegalArgumentException> { session.adopt(foreignTokens(lifetime = 60)) }
        assertFailsWith<IllegalArgumentException> { session.adopt(foreignTokens(lifetime = 0)) }
        assertFailsWith<IllegalArgumentException> { session.adopt(foreignTokens(lifetime = 86_401)) }

        assertNull(store.read())
    }

    @Test
    fun shouldRefuseANativePairWithoutAUsableRefreshToken() = runTest {
        val store = InMemoryTokenStore()
        val session = sessionOn(FakeAccountServer(), store)
        session.restore()

        assertFailsWith<IllegalArgumentException> { session.adopt(foreignTokens(refresh = null)) }
        assertFailsWith<IllegalArgumentException> { session.adopt(foreignTokens(refresh = " ")) }

        assertNull(store.read())
    }

    @Test
    fun shouldAcceptABrowserPairWhoseRefreshTokenLivesInACookie() = runTest {
        val store = InMemoryTokenStore()
        val session = sessionOn(FakeAccountServer(), store, cookieSession = true)
        session.restore()

        session.adopt(foreignTokens(refresh = null))

        assertNull(store.read()?.refreshToken)
        assertIs<AccountSessionState.SignedIn>(session.state.value)
    }

    @Test
    fun shouldRefuseTokensOfAnotherAccountWhileSomebodyIsSignedIn() = runTest {
        val server = FakeAccountServer()
        val store = InMemoryTokenStore()
        val session = sessionOn(server, store)
        session.signIn("malcolm", "pw")
        val before = assertNotNull(store.read())

        assertFailsWith<IllegalStateException> { session.adopt(foreignTokens(subject = "account-2")) }

        assertEquals(before, store.read())
        assertEquals("account-1", session.claims?.accountId)
    }

    @Test
    fun shouldReplaceThePairOfTheSameAccountForAStepUp() = runTest {
        val server = FakeAccountServer()
        val store = InMemoryTokenStore()
        val session = sessionOn(server, store)
        session.signIn("malcolm", "pw")

        session.adopt(foreignTokens())

        assertEquals("adopted-refresh", store.read()?.refreshToken)
    }

    @Test
    fun shouldAdoptAfterASignOut() = runTest {
        val server = FakeAccountServer()
        val store = InMemoryTokenStore()
        val session = sessionOn(server, store, listener = listener)
        session.signIn("malcolm", "pw")
        session.signOut()
        ended.clear()

        session.adopt(foreignTokens(subject = "account-2"))

        assertEquals("account-2", session.claims?.accountId)
        assertEquals("adopted-refresh", store.read()?.refreshToken)
        assertTrue(ended.isEmpty(), "the earlier sign-out was announced once, not again")
    }

    @Test
    fun shouldWaitForARenewalOnTheWireSoTheAdoptedPairIsTheOneThatStays() = runTest {
        val server = FakeAccountServer()
        val store = InMemoryTokenStore()
        val session = sessionOn(server, store)
        session.signIn("malcolm", "pw")
        server.accepted.clear()
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        server.onRefresh = {
            started.complete(Unit)
            release.await()
            tokens(server.issue())
        }

        val call = async { runCatching { session.account.profile() } }
        started.await()
        val adopting = async { session.adopt(foreignTokens()) }
        runCurrent()
        assertTrue(adopting.isActive, "adopt waits for the renewal that holds the lock")
        release.complete(Unit)
        call.await()
        adopting.await()

        assertEquals("adopted-refresh", store.read()?.refreshToken, "the renewal must not overwrite the adopted pair")
    }

    // --- restore ---

    @Test
    fun shouldRestoreSignedOutWhenNothingIsHeld() = runTest {
        val server = FakeAccountServer()
        val session = sessionOn(server, listener = listener)

        assertEquals(AccountSessionState.SignedOut(), session.restore())
        assertTrue(server.log.isEmpty(), "nothing held, nothing to ask the server")
        assertTrue(ended.isEmpty())
    }

    @Test
    fun shouldRestoreAFreshTokenWithoutAskingTheServer() = runTest {
        val server = FakeAccountServer()
        val store = InMemoryTokenStore()
        sessionOn(server, store).signIn("malcolm", "pw")
        val later = sessionOn(server, store)

        val state = later.restore()

        assertIs<AccountSessionState.SignedIn>(state)
        assertEquals(0, server.calls("/refresh"))
        assertEquals("account-1", later.claims?.accountId)
    }

    @Test
    fun shouldRenewADueTokenWhenRestoring() = runTest {
        val server = FakeAccountServer()
        val store = InMemoryTokenStore()
        val old = server.issue()
        store.write(KmpToken(old.accessToken, old.refreshToken, Clock.System.now() - 10.seconds))
        val session = sessionOn(server, store)

        assertIs<AccountSessionState.SignedIn>(session.restore())

        assertEquals(1, server.calls("/refresh"))
        assertEquals("refresh-2", store.read()?.refreshToken)
    }

    @Test
    fun shouldRestoreSignedOutAndSayWhyWhenTheServerRefusesTheHeldToken() = runTest {
        val server = FakeAccountServer()
        val store = InMemoryTokenStore()
        val old = server.issue()
        store.write(KmpToken(old.accessToken, old.refreshToken, Clock.System.now() - 10.seconds))
        server.onRefresh = { problem(HttpStatusCode.Unauthorized, "refresh_refused") }
        val session = sessionOn(server, store, listener = listener)

        val state = session.restore()

        assertEquals(AccountSessionState.SignedOut(SessionEndReason.REFRESH_REFUSED), state)
        assertEquals(listOf(SessionEndReason.REFRESH_REFUSED), ended)
        assertNull(store.read())
    }

    @Test
    fun shouldOpenSignedInOnTheHeldTokenWhenTheServerCannotBeReached() = runTest {
        val server = FakeAccountServer()
        val store = InMemoryTokenStore()
        val old = server.issue()
        store.write(KmpToken(old.accessToken, old.refreshToken, Clock.System.now() - 10.seconds))
        server.onRefresh = { throw Offline() }
        val session = sessionOn(server, store, listener = listener)

        val state = session.restore()

        assertIs<AccountSessionState.SignedIn>(state)
        assertEquals("refresh-1", store.read()?.refreshToken, "offline must not cost the session")
        assertTrue(ended.isEmpty())
    }

    @Test
    fun shouldDropAHeldTokenItCannotRead() = runTest {
        val store = InMemoryTokenStore()
        store.write(KmpToken("not-a-jwt", "refresh", Clock.System.now() + 600.seconds))
        val session = sessionOn(FakeAccountServer(), store, listener = listener)

        val state = session.restore()

        assertEquals(AccountSessionState.SignedOut(SessionEndReason.EXPIRED), state)
        assertNull(store.read())
        assertEquals(listOf(SessionEndReason.EXPIRED), ended)
    }

    @Test
    fun shouldEndAnExpiredTokenThatHasNothingToRenewItWith() = runTest {
        val server = FakeAccountServer()
        val store = InMemoryTokenStore()
        val old = server.issue(refreshToken = false)
        store.write(KmpToken(old.accessToken, null, Clock.System.now() - 10.seconds))
        val session = sessionOn(server, store, listener = listener)

        val state = session.restore()

        assertEquals(AccountSessionState.SignedOut(SessionEndReason.EXPIRED), state)
        assertEquals(0, server.calls("/refresh"))
        assertEquals(listOf(SessionEndReason.EXPIRED), ended)
    }

    @Test
    fun shouldContinueTheSessionOfABrowserCookie() = runTest {
        val server = FakeAccountServer()
        server.onRefresh = { tokens(server.issue(refreshToken = false)) }
        val store = InMemoryTokenStore()
        val session = sessionOn(server, store, listener = listener, cookieSession = true)

        val state = session.restore()

        assertIs<AccountSessionState.SignedIn>(state)
        assertEquals("{}", server.bodies["/auth/refresh"], "the browser attaches its own cookie")
        assertNull(store.read()?.refreshToken)
    }

    @Test
    fun shouldRestoreABrowserWithNoCookieSessionAsSignedOutWithoutTellingTheHook() = runTest {
        val server = FakeAccountServer()
        server.onRefresh = { problem(HttpStatusCode.Unauthorized, "refresh_refused") }
        val session = sessionOn(server, listener = listener, cookieSession = true)

        assertEquals(AccountSessionState.SignedOut(), session.restore())
        assertTrue(ended.isEmpty(), "nobody was signed in, so no session ended")
    }

    @Test
    fun shouldRenewABrowserSessionWithAnEmptyBody() = runTest {
        val server = FakeAccountServer()
        server.onRefresh = { tokens(server.issue(refreshToken = false)) }
        val session = sessionOn(server, cookieSession = true)
        session.restore()
        server.accepted.clear()

        session.account.profile()

        assertEquals(2, server.calls("/refresh"))
        assertEquals("{}", server.bodies["/auth/refresh"])
    }

    // --- proactive renewal ---

    private val start = Instant.fromEpochSeconds(1_700_000_000)

    private fun TestScope.virtualClock(): Clock =
        object : Clock {
            override fun now(): Instant = start + testScheduler.currentTime.milliseconds
        }

    // The test body suspends while the engine answers on another thread, and a suspended test lets the scheduler
    // skip ahead to the renewal loop's next wait; so the tests read WHEN each refresh arrived, never how many had by
    // the time they looked.
    private suspend fun awaitRefreshes(server: FakeAccountServer, count: Int) {
        withContext(Dispatchers.Default) {
            withTimeout(10.seconds) {
                while (server.calls("/refresh") < count) {
                    delay(5)
                }
            }
        }
    }

    @Test
    fun shouldRenewTheAccessTokenAheadOfItsExpiryWithoutAnyRequest() = runTest {
        val clock = virtualClock()
        val server = FakeAccountServer(clock)
        val session = sessionOn(server, clock = clock)
        session.signIn("malcolm", "pw")
        session.keepRenewed(backgroundScope)

        advanceTimeBy(839.seconds)
        runCurrent()

        assertEquals(0, server.calls("/refresh"), "not yet due: 900 s of life less the 60 s skew")

        advanceTimeBy(1.seconds)
        runCurrent()
        awaitRefreshes(server, 2)
        val times = server.refreshTimes.toList()

        assertEquals(start + 840.seconds, times[0], "the first renewal is due 60 s before the 900 s are up")
        assertEquals(start + 1_680.seconds, times[1], "and each renewal schedules the next the same way")
        assertEquals(0, server.calls("/account"), "no request caused a renewal")
    }

    @Test
    fun shouldTryAgainAfterTheConfiguredWaitWhenAProactiveRenewalFails() = runTest {
        val clock = virtualClock()
        val server = FakeAccountServer(clock)
        val session = sessionOn(server, clock = clock)
        session.signIn("malcolm", "pw")
        var attempts = 0
        server.onRefresh = {
            attempts++
            if (attempts == 1) throw Offline() else tokens(server.issue())
        }
        session.keepRenewed(backgroundScope, retryDelay = 5.seconds)

        advanceTimeBy(839.seconds)
        advanceTimeBy(1.seconds)
        runCurrent()
        awaitRefreshes(server, 2)
        val times = server.refreshTimes.toList()

        assertEquals(start + 840.seconds, times[0])
        assertEquals(start + 845.seconds, times[1], "the second try comes retryDelay after the failed one")
    }

    @Test
    fun shouldWaitForASignInBeforeRenewingAnything() = runTest {
        val clock = virtualClock()
        val server = FakeAccountServer(clock)
        val session = sessionOn(server, clock = clock)
        session.keepRenewed(backgroundScope)

        advanceTimeBy(3_600.seconds)
        runCurrent()

        assertTrue(server.log.isEmpty())
    }

    @Test
    fun shouldRefuseARenewalLoopThatCouldNotWait() = runTest {
        val session = sessionOn(FakeAccountServer())

        assertFailsWith<IllegalArgumentException> { session.keepRenewed(backgroundScope, retryDelay = 0.seconds) }
        assertFailsWith<IllegalArgumentException> {
            session.keepRenewed(backgroundScope, retryDelay = 10.seconds, maxRetryDelay = 5.seconds)
        }
    }
}
