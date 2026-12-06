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

@file:OptIn(ExperimentalWasmJsInterop::class)

package dev.daymor.ultimanexus.kmp.frontend

import androidx.navigation.ExperimentalBrowserHistoryApi
import androidx.navigation.NavController
import androidx.navigation.bindToBrowserNavigation
import kotlin.js.ExperimentalWasmJsInterop
import kotlinx.browser.window
import org.w3c.dom.PopStateEvent
import org.w3c.dom.events.Event

/**
 * Makes the browser's Back and Forward buttons, and its address, follow the application's navigation.
 *
 * Without it a Compose page is one document as far as the browser knows: moving between screens adds nothing to its
 * history, so Back leaves the application instead of returning to the previous screen. Bound, every destination the
 * controller reaches becomes a history entry whose address fragment names the route, and Back and Forward move the
 * controller through them.
 *
 * It runs for as long as the binding should last, so it is called from the coroutine the navigation host is composed in
 * — typically handed to the application as a callback from the web entry point:
 * ```kotlin
 * browserApp {
 *     TicketApp(onNavHostReady = { navController -> navController.bindToBrowserHistory() })
 * }
 * ```
 *
 * and, in the application, run once the host exists:
 * ```kotlin
 * val navController = rememberNavController()
 * NavHost(navController, startDestination = TicketRoutes.List) { TicketGraph(navController, state) }
 * LaunchedEffect(navController) { onNavHostReady(navController) }
 * ```
 *
 * An application may replace its navigation host while the page lives — a sign-in gate that gives way to the signed-in
 * application and back. Each host binds its own controller, and the entries an earlier host left in the history are
 * skipped on Back rather than restored, since they name destinations the current controller does not have; restoring
 * one would throw. Within one host, Back and Forward behave as the navigation library's binding defines them.
 *
 * A restored back stack adds several controller entries for one history entry, so Back after it leaves the stack the
 * controller holds. The application shell's tabs therefore do not restore a saved stack unless a tab asks for it
 * (`ShellTab.restoreState`); an application with its own bottom bar should not restore stacks either while bound.
 */
// The browser-history binding is still experimental in the navigation library, like the rest of the
// web target. Confining the opt-in here keeps it out of application and generated code; the day the
// API stabilises this line is the only change.
@OptIn(ExperimentalBrowserHistoryApi::class)
public suspend fun NavController.bindToBrowserHistory() {
    var originIndex = NO_INDEX
    val stopTracking = listenToEntryChanges { originIndex = it }

    // The navigation library's popstate listener, registered after this one, navigates by the route string in the
    // entry (compose-multiplatform-core navigation-runtime, webMain BrowserHistory.kt): given an entry another host
    // wrote it asks this controller for a destination it does not have, which throws. Stopping propagation keeps the
    // library from seeing the entry, and the traversal is continued in the direction the person was already going.
    val skipForeignEntries: (Event) -> Unit = { event ->
        val state = (event as? PopStateEvent)?.state?.toString()

        if (state != null && !ownsHistoryState(state)) {
            event.stopImmediatePropagation()
            window.history.go(stepPastForeignEntry(originIndex, currentEntryIndex(), entryCount()))
        }
    }

    // On the first bind the library restores the route in the address; one this host's graph does not have (the
    // sign-in gate's, left by the host that was replaced) is cleared first so no warning is logged.
    if (!ownsAddressFragment(decodedFragment())) {
        clearAddressFragment()
    }

    window.addEventListener("popstate", skipForeignEntries)
    try {
        bindToBrowserNavigation()
    } finally {
        window.removeEventListener("popstate", skipForeignEntries)
        stopListening(stopTracking)
    }
}

private const val NO_INDEX = -1

@JsFun(
    """
    () => {
        try { return decodeURIComponent(window.location.hash.substring(1)); } catch (e) { return ''; }
    }
    """
)
private external fun decodedFragment(): String

@JsFun("() => window.history.replaceState(window.history.state, '', window.location.pathname + window.location.search)")
private external fun clearAddressFragment()

// The Navigation API (a baseline feature since 2026) numbers the session history entries; the History API does not,
// and `popstate` does not say whether the person went Back or Forward. `currententrychange` fires before `popstate`
// and names the entry the traversal left. Without the API every function reports no index.
@JsFun(
    """
    (onOrigin) => {
        const navigation = window.navigation;
        if (!navigation) return () => {};
        const listener = (event) => onOrigin(event.from.index);
        navigation.addEventListener('currententrychange', listener);
        return () => navigation.removeEventListener('currententrychange', listener);
    }
    """
)
private external fun listenToEntryChanges(onOrigin: (Int) -> Unit): JsAny

@JsFun("(stop) => stop()") private external fun stopListening(stop: JsAny)

@JsFun("() => window.navigation ? window.navigation.currentEntry.index : -1")
private external fun currentEntryIndex(): Int

@JsFun("() => window.navigation ? window.navigation.entries().length : 0") private external fun entryCount(): Int
