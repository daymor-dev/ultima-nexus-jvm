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

/**
 * What choosing a tab does.
 *
 * Decided from two facts, so the rule is a unit test and not a property of a navigation controller: whether the
 * destination on screen already belongs to the tab, and whether the tab restores the stack it was left with.
 *
 * ```kotlin
 * when (val action = tabActionFor(ownsCurrent = tab.owns(current), restoreState = tab.restoreState)) {
 *     TabAction.PopToRoot -> navController.popBackStack(tab.route, inclusive = false)
 *     is TabAction.Switch -> navController.navigate(tab.route) { restoreState = action.restoreState }
 * }
 * ```
 */
internal sealed interface TabAction {

    /** The tab is already showing one of its destinations: go back to its root, which is what a second tap means. */
    data object PopToRoot : TabAction

    /**
     * Another place is showing: switch to the tab.
     *
     * @property restoreState whether to bring back the stack the tab was left with.
     */
    data class Switch(val restoreState: Boolean) : TabAction
}

/**
 * Decides what choosing a tab does.
 *
 * @param ownsCurrent whether the destination on screen belongs to the tab.
 * @param restoreState whether the tab restores the stack it was left with.
 * @return [TabAction.PopToRoot] when the tab is already showing, else a [TabAction.Switch].
 */
internal fun tabActionFor(ownsCurrent: Boolean, restoreState: Boolean): TabAction {
    if (ownsCurrent) {
        return TabAction.PopToRoot
    }

    return TabAction.Switch(restoreState)
}
