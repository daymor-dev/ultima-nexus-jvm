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

import kotlin.test.Test
import kotlin.test.assertEquals

/** Tests for [tabActionFor]: a second tap on a tab goes to its root, whatever the tab restores. */
class TabActionTest {

    @Test
    fun shouldGoToTheRootWhenTheShowingScreenBelongsToTheTab() {
        assertEquals(TabAction.PopToRoot, tabActionFor(ownsCurrent = true, restoreState = false))
        assertEquals(TabAction.PopToRoot, tabActionFor(ownsCurrent = true, restoreState = true))
    }

    @Test
    fun shouldLandOnTheRootWithoutRestoringWhenAnotherPlaceShowsAndTheTabDoesNotRestore() {
        assertEquals(TabAction.Switch(restoreState = false), tabActionFor(ownsCurrent = false, restoreState = false))
    }

    @Test
    fun shouldRestoreTheLeftStackOnlyWhenTheTabAsksForIt() {
        assertEquals(TabAction.Switch(restoreState = true), tabActionFor(ownsCurrent = false, restoreState = true))
    }

    @Test
    fun shouldNotRestoreByDefault() {
        assertEquals(false, ShellTab("route", "Route").restoreState)
    }
}
