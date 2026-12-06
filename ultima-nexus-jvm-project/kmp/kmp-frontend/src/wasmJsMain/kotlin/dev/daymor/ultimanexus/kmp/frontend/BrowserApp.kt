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

import androidx.compose.runtime.Composable
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport

/**
 * Mounts a generated frontend into the browser page.
 *
 * On the web Compose renders onto a canvas rather than into DOM elements, so the same composables that run on the JVM
 * run here unchanged — which is what makes the browser a real target rather than a separate port. What differs is only
 * the entry point, and this is it:
 * ```kotlin
 * fun main() {
 *     val state = TicketScreenState(TicketClient(transport), MainScope())
 *
 *     browserApp {
 *         val navController = rememberNavController()
 *         NavHost(navController, startDestination = TicketRoutes.List) {
 *             TicketGraph(navController, state)
 *         }
 *     }
 * }
 * ```
 *
 * No global CSS is injected, so the host page keeps full control of how the canvas is sized and positioned. Give the
 * container an explicit size, or the canvas has none to fill.
 *
 * @param content the application's root composable.
 */
// ComposeViewport is still experimental on the Wasm target — the whole web target is — and there
// is no stable alternative entry point. Confining the opt-in here means consumer code and
// generated code never carry it; the day the API stabilises this line is the only change.
@OptIn(ExperimentalComposeUiApi::class)
public fun browserApp(content: @Composable () -> Unit) {
    ComposeViewport { content() }
}
