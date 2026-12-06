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
import androidx.navigation.NavHostController
import dev.daymor.ultimanexus.kmp.frontend.ViewerRoles
import kotlinx.coroutines.flow.StateFlow

/*
 * Compiles the shapes an application uses the gate over its own state, the gate over a decision it built, and the tab
 * bar beside its own pieces. Nothing runs them: the point is that the public signatures read the way the documentation
 * says they do.
 */

@Composable
internal fun GateOverAnApplicationState(screen: StateFlow<String>, content: @Composable (ViewerRoles) -> Unit) {
    SessionGate(
        state = screen,
        decide = { current -> GateDecision.signedInOrOut(ViewerRoles.of("LISTENER").takeIf { current == "home" }) },
        wait = {},
        signedOut = {},
        content = content,
    )
}

@Composable
internal fun GateOverADecision(decision: GateDecision, content: @Composable (ViewerRoles) -> Unit) {
    SessionGate(decision = decision, wait = {}, signedOut = { _ -> }, content = content)
}

@Composable
internal fun TabBarBesideAnotherPiece(navController: NavHostController, tabs: List<ShellTab>) {
    ShellTabBar(navController, tabs)
}
