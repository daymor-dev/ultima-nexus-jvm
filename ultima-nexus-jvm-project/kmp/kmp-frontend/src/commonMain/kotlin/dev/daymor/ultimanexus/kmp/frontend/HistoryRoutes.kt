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

package dev.daymor.ultimanexus.kmp.frontend

import androidx.navigation.NavController
import androidx.navigation.NavDestination
import androidx.navigation.NavGraph

/**
 * The separator a browser history entry uses between the routes of one navigation stack.
 *
 * It is the format of the navigation library's own browser binding, which stores a stack as its routes, one per line.
 */
private const val ROUTE_SEPARATOR = '\n'

/**
 * Whether every route of a browser history entry belongs to this controller's navigation graph.
 *
 * A page can outlive the navigation host that wrote an entry: an application that swaps hosts — a sign-in gate that is
 * replaced by the signed-in application and back — leaves the first host's entries in the history. Asking the newer
 * controller to restore one is a navigation to a destination it does not have, which throws.
 *
 * Routes are compared by the part that names the destination, the text before the first `/` or `?`, because the entry
 * holds the route with its arguments filled in while the graph holds the pattern.
 *
 * @param historyState the entry's stack, as the browser binding stores it: routes separated by line breaks.
 * @return `true` when every route names a destination of this graph.
 */
internal fun NavController.ownsHistoryState(historyState: String): Boolean {
    val owned = graph.leafDestinations().mapNotNull { it.route }.map(::routeName).toSet()

    return historyState.split(ROUTE_SEPARATOR).filter { it.isNotEmpty() }.all { routeName(it) in owned }
}

/**
 * Whether the address fragment the page was opened with names a destination of this controller's graph, or none at all.
 *
 * The navigation library's browser binding restores the route in the address when it binds. A page that swaps hosts
 * leaves the first host's route there — the sign-in gate's, when the signed-in host binds — and asking the new
 * controller for it logs "Can't navigate to ... not in the navigation graph". An address this returns `false` for is
 * cleared before the binding sees it, so the host starts at its own start destination.
 *
 * @param fragment the decoded text after `#`; a leading `/` is ignored, an empty one names nothing.
 * @return `true` when the fragment is empty or names a destination of this graph.
 */
internal fun NavController.ownsAddressFragment(fragment: String): Boolean {
    val route = fragment.trimStart('/')

    return route.isEmpty() || ownsHistoryState(route)
}

private fun NavGraph.leafDestinations(): Sequence<NavDestination> =
    asSequence().flatMap { child -> if (child is NavGraph) child.leafDestinations() else sequenceOf(child) }

private fun routeName(route: String): String = route.substringBefore('/').substringBefore('?')

/**
 * How far to move through the session history to get past an entry that is not this controller's.
 *
 * The person is moving away from the entry at [originIndex] onto the foreign one at [foreignIndex]; the skip continues
 * in that direction, so Forward onto a foreign entry goes on forward rather than bouncing the person back. When there
 * is no entry beyond the foreign one — it is the first or the last in the history — the skip returns to the entry the
 * person came from instead of stopping on a page the controller cannot show. A browser that numbers no entries reports
 * [originIndex] or [foreignIndex] as negative; the direction is then taken to be Back, the only one a History API
 * listener can assume.
 *
 * @param originIndex the index of the entry the traversal left.
 * @param foreignIndex the index of the foreign entry it arrived on.
 * @param entryCount how many entries the session history holds.
 * @return the offset to hand to `history.go`: `1` to go forward, `-1` to go back.
 */
internal fun stepPastForeignEntry(originIndex: Int, foreignIndex: Int, entryCount: Int): Int {
    if (originIndex < 0 || foreignIndex < 0) return BACK

    val step = if (foreignIndex > originIndex) FORWARD else BACK

    return if (foreignIndex + step in 0 until entryCount) step else -step
}

private const val BACK = -1

private const val FORWARD = 1
