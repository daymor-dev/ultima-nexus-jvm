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

import dev.daymor.ultimanexus.kmp.account.AccountSessionState
import dev.daymor.ultimanexus.kmp.account.SessionEndReason
import dev.daymor.ultimanexus.kmp.frontend.ViewerRoles

/**
 * What the window shows for a session state.
 *
 * The decision is a plain function of the state so the rule that matters, that the application is shown only to a
 * signed-in session, is a unit test and not a property of some composable. It fails closed: [Content] is produced for
 * exactly one state, and every other state, one added to [AccountSessionState] later included, has a decision that
 * shows no data.
 *
 * ```kotlin
 * when (val decision = GateDecision.of(session.state.value)) {
 *     GateDecision.Wait -> showSplash()
 *     is GateDecision.SignedOut -> showSignIn(decision.reason)
 *     is GateDecision.Content -> showApp(decision.viewer)
 * }
 * ```
 */
public sealed interface GateDecision {

    /** Nothing is known yet: show a neutral placeholder, neither the sign-in screen nor the app. */
    public data object Wait : GateDecision

    /**
     * Nobody is signed in.
     *
     * @property reason why the previous session ended, or `null` when there was none.
     */
    public data class SignedOut(val reason: SessionEndReason?) : GateDecision

    /**
     * Somebody is signed in.
     *
     * @property viewer the subject and roles of the account, for the screens' usability checks; the server still
     *   authorises every call.
     */
    public data class Content(val viewer: ViewerRoles) : GateDecision

    public companion object {

        /**
         * Reads the decision off a session state.
         *
         * @param state the state to read.
         * @return the decision; [Content] only for a signed-in state.
         */
        public fun of(state: AccountSessionState): GateDecision =
            when (state) {
                AccountSessionState.Unknown -> Wait
                is AccountSessionState.SignedOut -> SignedOut(state.reason)
                is AccountSessionState.SignedIn ->
                    Content(ViewerRoles.signedIn(state.claims.accountId, state.claims.roles))
            }

        /**
         * Reads a decision off an application-owned state: signed in when there is a viewer, signed out when there is
         * not.
         *
         * The safe default for a state machine of the application's own: whatever cannot be read as a signed-in viewer,
         * a missing one included, shows no data.
         *
         * ```kotlin
         * GateDecision.signedInOrOut(claims?.let { ViewerRoles.signedIn(it.accountId, it.roles) })
         * ```
         *
         * @param viewer who is signed in, or `null` when nobody is or the state cannot say.
         * @param reason why the last session ended, shown by the signed-out screen.
         * @return [Content] for a viewer, [SignedOut] for none.
         */
        public fun signedInOrOut(viewer: ViewerRoles?, reason: SessionEndReason? = null): GateDecision {
            if (viewer == null) {
                return SignedOut(reason)
            }

            return Content(viewer)
        }
    }
}
