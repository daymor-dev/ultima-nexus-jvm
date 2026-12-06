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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import dev.daymor.ultimanexus.kmp.account.AccountSession
import dev.daymor.ultimanexus.kmp.account.SessionEndReason
import dev.daymor.ultimanexus.kmp.frontend.ViewerRoles
import kotlinx.coroutines.flow.StateFlow

/**
 * Shows the application only while somebody is signed in.
 *
 * `content` is composed for a signed-in session and for nothing else, and leaves the composition the moment the session
 * ends, so the screens and state holders below it are released with it. There is no sign-in screen here: `signedOut` is
 * the application's.
 *
 * ```kotlin
 * SessionGate(
 *     session = session,
 *     wait = { Text("...") },
 *     signedOut = { reason -> SignInScreen(session, reason) },
 * ) { viewer ->
 *     TicketsNavigation(viewer)
 * }
 * ```
 *
 * @param session the session whose state is observed.
 * @param wait shown until the session was restored.
 * @param signedOut shown when nobody is signed in, told why the last session ended.
 * @param content the application, given who is signed in.
 */
@Composable
public fun SessionGate(
    session: AccountSession,
    wait: @Composable () -> Unit,
    signedOut: @Composable (SessionEndReason?) -> Unit,
    content: @Composable (ViewerRoles) -> Unit,
) {
    val state by session.state.collectAsState()

    SessionGate(GateDecision.of(state), wait, signedOut, content)
}

/**
 * Shows the application only while an application-owned state machine says somebody is signed in.
 *
 * For an application whose sign-in has more states than the session's (registration, recovery, code entry, an account
 * screen), so that the session state alone cannot say what to show. The application maps its own state to a
 * [GateDecision] with [decide], and the gate is as strict as the session one: `content` is composed only for
 * [GateDecision.Content]. Build the decision with [GateDecision.signedInOrOut] and a state that cannot be read as
 * signed in is signed out, which is the safe default.
 *
 * ```kotlin
 * SessionGate(
 *     state = auth.screen,
 *     decide = { screen ->
 *         GateDecision.signedInOrOut(auth.viewer.takeIf { screen == AuthState.Screen.SignedIn })
 *     },
 *     wait = { Text("...") },
 *     signedOut = { AuthScreens(auth) },
 * ) { viewer ->
 *     TicketsNavigation(viewer)
 * }
 * ```
 *
 * @param S the application's state.
 * @param state the state observed.
 * @param decide maps a state to what the window shows; called on every change.
 * @param wait shown while the decision is [GateDecision.Wait].
 * @param signedOut shown while the decision is [GateDecision.SignedOut], told why the last session ended.
 * @param content the application, given who is signed in.
 */
@Composable
public fun <S> SessionGate(
    state: StateFlow<S>,
    decide: (S) -> GateDecision,
    wait: @Composable () -> Unit,
    signedOut: @Composable (SessionEndReason?) -> Unit,
    content: @Composable (ViewerRoles) -> Unit,
) {
    val current by state.collectAsState()

    SessionGate(decide(current), wait, signedOut, content)
}

/**
 * Shows what a decision calls for, and the application only for [GateDecision.Content].
 *
 * The part the other gates share, public for an application that reads several state holders and builds the decision
 * itself.
 *
 * @param decision what the window shows.
 * @param wait shown while the decision is [GateDecision.Wait].
 * @param signedOut shown while the decision is [GateDecision.SignedOut], told why the last session ended.
 * @param content the application, given who is signed in.
 */
@Composable
public fun SessionGate(
    decision: GateDecision,
    wait: @Composable () -> Unit,
    signedOut: @Composable (SessionEndReason?) -> Unit,
    content: @Composable (ViewerRoles) -> Unit,
) {
    when (decision) {
        GateDecision.Wait -> wait()
        is GateDecision.SignedOut -> signedOut(decision.reason)
        is GateDecision.Content -> content(decision.viewer)
    }
}
