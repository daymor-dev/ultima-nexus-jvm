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

package dev.daymor.ultimanexus.kmp.shell

import dev.daymor.ultimanexus.kmp.account.AccountClaims
import dev.daymor.ultimanexus.kmp.account.AccountSessionState
import dev.daymor.ultimanexus.kmp.account.SessionEndReason
import dev.daymor.ultimanexus.kmp.frontend.ViewerRoles
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.time.Instant

/** Tests for [GateDecision]: the app is shown to a signed-in session and to nothing else. */
class GateDecisionTest {

    @Test
    fun shouldWaitWhenSessionWasNotRestored() {
        assertEquals(GateDecision.Wait, GateDecision.of(AccountSessionState.Unknown))
    }

    @Test
    fun shouldShowSignedOutWithTheReasonWhenSessionEnded() {
        for (reason in listOf(null) + SessionEndReason.entries) {
            assertEquals(GateDecision.SignedOut(reason), GateDecision.of(AccountSessionState.SignedOut(reason)))
        }
    }

    @Test
    fun shouldOfferContentOnlyWhenSignedIn() {
        val states =
            listOf(AccountSessionState.Unknown, AccountSessionState.SignedOut()) +
                SessionEndReason.entries.map { AccountSessionState.SignedOut(it) }

        for (state in states) {
            assertFalse(GateDecision.of(state) is GateDecision.Content, "no content for $state")
        }
    }

    @Test
    fun shouldCarryTheSubjectAndRolesOfTheSignedInAccount() {
        val claims = AccountClaims(accountId = "acct-1", roles = setOf("AGENT"))
        val decision = GateDecision.of(AccountSessionState.SignedIn(claims, Instant.fromEpochSeconds(1_000)))

        assertIs<GateDecision.Content>(decision)
        assertEquals(ViewerRoles.signedIn("acct-1", "AGENT"), decision.viewer)
        assertFalse(decision.viewer.canPerform(setOf("ADMIN")))
    }

    @Test
    fun shouldTreatAnApplicationStateWithNoViewerAsSignedOut() {
        assertEquals(GateDecision.SignedOut(null), GateDecision.signedInOrOut(null))
        assertEquals(
            GateDecision.SignedOut(SessionEndReason.EXPIRED),
            GateDecision.signedInOrOut(null, SessionEndReason.EXPIRED),
        )
    }

    @Test
    fun shouldOfferContentForAnApplicationStateThatNamesAViewer() {
        val viewer = ViewerRoles.signedIn("acct-2", "LISTENER")

        assertEquals(GateDecision.Content(viewer), GateDecision.signedInOrOut(viewer))
    }
}
