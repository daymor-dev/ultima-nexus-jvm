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

package dev.daymor.ultimanexus.kmp.frontend

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlinx.coroutines.test.runTest

/**
 * Unit tests for the federated sign-in seam.
 *
 * The seam is an interface, so what is worth asserting is its **contract**: that the three outcomes are
 * distinguishable, that a cancellation is not an error, that a failure carries a translatable kind rather than free
 * text, and that the provider is named by its registration id rather than by a URL the client could be pointed away
 * with.
 */
class FederatedSignInTest {

    /** The provider every probe names. */
    private val provider = "google"

    /** The signed-in session's token a connection is made with. */
    private val accessToken = "access-token"

    /** What an implementation logs beside a failure kind. */
    private val detail = "custom tab unavailable"

    @Test
    fun shouldReportCancelledRatherThanFailedWhenTheAttemptIsDismissed() = runTest {
        val signIn = FederatedSignIn { FederatedSignInResult.Cancelled }

        val result = signIn.authenticate(provider)

        assertIs<FederatedSignInResult.Cancelled>(result)
        assertNotEquals<FederatedSignInResult>(FederatedSignInResult.Succeeded, result)
    }

    @Test
    fun shouldCarryNothingOnSuccessSoNoScreenReadsCredentialsOffIt() = runTest {
        val signIn = FederatedSignIn { FederatedSignInResult.Succeeded }

        assertIs<FederatedSignInResult.Succeeded>(signIn.authenticate(provider))
    }

    @Test
    fun shouldCarryTranslatableKindOnFailure() = runTest {
        val signIn = FederatedSignIn { FederatedSignInResult.Failed(FederatedFailureKind.OFFLINE) }

        val result = signIn.authenticate(provider)

        assertEquals(FederatedSignInResult.Failed(FederatedFailureKind.OFFLINE), result)
    }

    @Test
    fun shouldKeepDetailBesideKindWhenImplementationGivesOne() = runTest {
        val signIn = FederatedSignIn { FederatedSignInResult.Failed(FederatedFailureKind.BROWSER, detail) }

        val result = signIn.authenticate(provider)

        // The detail is for a log; the kind is what a screen renders, so both must survive.
        assertEquals(FederatedSignInResult.Failed(FederatedFailureKind.BROWSER, detail), result)
    }

    @Test
    fun shouldReportTakenWhenConnectingProviderAlreadyOpensAnotherAccount() = runTest {
        var connectedWith: Pair<String, String>? = null
        val connection = FederatedConnection { named, token ->
            connectedWith = named to token
            FederatedSignInResult.Failed(FederatedFailureKind.TAKEN)
        }

        val result = connection.connect(provider, accessToken)

        assertEquals(FederatedSignInResult.Failed(FederatedFailureKind.TAKEN), result)
        assertEquals(provider to accessToken, connectedWith)
    }

    @Test
    fun shouldNameTheProviderByRegistrationIdRatherThanEndpoint() = runTest {
        var asked: String? = null
        val signIn = FederatedSignIn { named ->
            asked = named
            FederatedSignInResult.Succeeded
        }

        signIn.authenticate(provider)

        // A client holding an authorization URL can be pointed at a different one; a registration id
        // is resolved by the server, which is what keeps the endpoint out of the client entirely.
        assertEquals(provider, asked)
    }

    @Test
    fun shouldKeepTheThreeOutcomesDistinguishable() {
        val outcomes =
            listOf<FederatedSignInResult>(
                FederatedSignInResult.Succeeded,
                FederatedSignInResult.Cancelled,
                FederatedSignInResult.Failed(FederatedFailureKind.REFUSED),
            )

        assertEquals(3, outcomes.distinct().size)
    }
}
