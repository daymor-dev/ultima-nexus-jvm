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
import androidx.compose.runtime.Immutable
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import dev.daymor.ultimanexus.kmp.frontend.ViewerRoles
import kotlin.reflect.KClass

/**
 * One top-level place of the application, shown as an item of the bottom bar.
 *
 * A tab is a place, and the places below it (a detail screen, a form, a list of its own) belong to it: `owns` says
 * which destinations those are, so the bar keeps the tab highlighted on a sub-screen and a tap on it goes back to the
 * tab's root instead of restoring the sub-screen.
 *
 * ```kotlin
 * val tabs = listOf(
 *     ShellTab(
 *         TicketRoutes.List,
 *         "Tickets",
 *         owns = ownsAnyOf(TicketRoutes.List::class, TicketRoutes.Detail::class, TicketRoutes.Form::class),
 *     ) { Icon(Icons.Filled.List, contentDescription = null) },
 *     ShellTab(AdminRoutes.Home, "Admin", requiredRole = "ADMIN") { Icon(Icons.Filled.Settings, null) },
 * )
 * ```
 *
 * @property route the destination the tab switches to, and the root it returns to.
 * @property label the tab's text.
 * @property requiredRole the role that makes the tab visible, or `null` for everyone. This decides what is drawn, never
 *   what is allowed: the server authorises every call again.
 * @param owns which destinations belong to the tab, or `null` for the destinations of the type of [route] only; see
 *   [ownsAnyOf].
 * @property restoreState whether switching to the tab brings back the stack it was left with. Off by default: a switch
 *   lands on the tab's root. A restored stack puts several destinations on the controller at once, and the browser's
 *   history records one entry for them, so with the browser history bound Back would leave the stack the controller
 *   holds. Turn it on for a tab with state worth keeping, such as a scroll position, when it has no sub-screens or the
 *   application is not bound to the browser's history.
 * @property icon draws the tab's icon.
 */
@Immutable
public class ShellTab(
    public val route: Any,
    public val label: String,
    public val requiredRole: String? = null,
    owns: ((NavDestination) -> Boolean)? = null,
    public val restoreState: Boolean = false,
    public val icon: @Composable () -> Unit = {},
) {

    private val ownership: (NavDestination) -> Boolean = owns ?: { destination -> destination.hasRoute(route::class) }

    /**
     * Whether a destination belongs to this tab.
     *
     * @param destination the destination to test.
     * @return `true` for the tab's own root and every destination its [owns] function claims.
     */
    public fun owns(destination: NavDestination): Boolean = ownership(destination)
}

/**
 * Says which destinations belong to a tab, by their route types.
 *
 * ```kotlin
 * ShellTab(ManageRoutes.Home, "Manage", owns = ownsAnyOf(ManageRoutes.Home::class, ManageRoutes.Stats::class))
 * ```
 *
 * @param routes the route types of the tab's destinations, its root included.
 * @return a function true for a destination of one of those types.
 */
public fun ownsAnyOf(vararg routes: KClass<*>): (NavDestination) -> Boolean {
    val owned = routes.toList()

    return { destination -> owned.any { route -> destination.hasRoute(route) } }
}

/**
 * The tabs a viewer is shown.
 *
 * @param viewer who is using the app.
 * @return the tabs whose required role the viewer holds, in order.
 */
public fun List<ShellTab>.visibleTo(viewer: ViewerRoles): List<ShellTab> = filter { tab ->
    tab.requiredRole == null || viewer.canPerform(setOf(tab.requiredRole))
}
