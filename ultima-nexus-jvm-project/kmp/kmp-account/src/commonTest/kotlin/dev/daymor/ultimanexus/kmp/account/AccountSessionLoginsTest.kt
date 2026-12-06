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

import dev.daymor.ultimanexus.kmp.client.KmpClientException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

/**
 * Tests when the session hands a login to the platform's password manager: after the server accepted it and never
 * before, and never so that the manager can fail the call.
 */
class AccountSessionLoginsTest {

    private val kept = mutableListOf<StoredLogin>()

    private val keeper = LoginKeeper { login -> kept += login }

    @Test
    fun shouldOfferTheLoginOnceTheServerAcceptedTheSignIn() = runTest {
        val session = sessionOn(FakeAccountServer(), logins = keeper)

        session.signIn("malcolm", "secret-pw")

        assertEquals(listOf(StoredLogin("malcolm", "secret-pw")), kept)
    }

    @Test
    fun shouldOfferNothingWhenTheServerRefusedTheSignIn() = runTest {
        val server = FakeAccountServer()
        val session = sessionOn(server, logins = keeper)
        server.refuseSignIn = true

        assertFailsWith<KmpClientException> { session.signIn("malcolm", "wrong") }

        assertTrue(kept.isEmpty(), "a refused password must never reach the password manager")
    }

    @Test
    fun shouldOfferTheRegisteredLogin() = runTest {
        val session = sessionOn(FakeAccountServer(), logins = keeper)

        session.register("malcolm", "m@example.com", "chosen-secret")

        assertEquals(listOf(StoredLogin("malcolm", "chosen-secret")), kept)
    }

    @Test
    fun shouldOfferAResetOnlyWhereTheUsernameIsKnown() = runTest {
        val session = sessionOn(FakeAccountServer(), logins = keeper)

        session.resetPassword("123456", "fresh-secret")
        session.resetPassword("123456", "fresh-secret", username = "malcolm")

        assertEquals(listOf(StoredLogin("malcolm", "fresh-secret")), kept)
    }

    @Test
    fun shouldOfferTheNewPasswordOfAChangeUnderTheSignedInUsername() = runTest {
        val session = sessionOn(FakeAccountServer(), logins = keeper)
        session.signIn("malcolm", "old-secret")
        kept.clear()

        session.changePassword("old-secret", "123456", "new-secret")

        assertEquals(listOf(StoredLogin("malcolm", "new-secret")), kept)
    }

    @Test
    fun shouldOfferTheFirstPasswordUnderTheSignedInUsername() = runTest {
        val session = sessionOn(FakeAccountServer(), logins = keeper)
        session.signIn("malcolm", "old-secret")
        kept.clear()

        session.setFirstPassword("first-secret")

        assertEquals(listOf(StoredLogin("malcolm", "first-secret")), kept)
    }

    @Test
    fun shouldNotFailASignInBecauseThePasswordManagerFailed() = runTest {
        val session = sessionOn(FakeAccountServer(), logins = { error("the password manager is locked") })

        val claims = session.signIn("malcolm", "secret-pw")

        assertEquals("malcolm", claims.username)
        assertIs<AccountSessionState.SignedIn>(session.state.value)
    }
}
