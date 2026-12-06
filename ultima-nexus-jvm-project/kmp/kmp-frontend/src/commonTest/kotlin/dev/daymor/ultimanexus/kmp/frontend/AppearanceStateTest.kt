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

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest

/** Unit tests for [UiAppearance], [AppearanceState] and the preference seam behind them. */
class AppearanceStateTest {

    /** A token no version of this enum has ever written. */
    private val unknownToken = "solarized"

    /** A store that records what it was told, so `applied` can be asserted. */
    private class RecordingStore : PreferenceStore {

        val written: MutableList<Pair<String, String>> = mutableListOf()
        val applied: MutableList<Pair<String, String>> = mutableListOf()
        var stored: String? = null

        override suspend fun read(key: String): String? = stored

        override suspend fun write(key: String, value: String) {
            written += key to value
            stored = value
        }

        override suspend fun applied(key: String, value: String) {
            applied += key to value
        }
    }

    @Test
    fun shouldFollowTheSystemWhenFollowingTheSystemIsChosen() {
        assertTrue(UiAppearance.SYSTEM.isDark(systemDark = true))
        assertFalse(UiAppearance.SYSTEM.isDark(systemDark = false))
    }

    @Test
    fun shouldIgnoreTheSystemWhenAnAppearanceIsChosen() {
        assertFalse(UiAppearance.LIGHT.isDark(systemDark = true))
        assertTrue(UiAppearance.DARK.isDark(systemDark = false))
    }

    @Test
    fun shouldFollowTheSystemWhenTheStoredTokenIsAbsentOrNotUnderstood() {
        assertEquals(UiAppearance.SYSTEM, UiAppearance.of(null))
        assertEquals(UiAppearance.SYSTEM, UiAppearance.of(""))
        assertEquals(UiAppearance.SYSTEM, UiAppearance.of(unknownToken))
    }

    @Test
    fun shouldReadBackEveryTokenItWrites() {
        for (appearance in UiAppearance.entries) {
            assertEquals(appearance, UiAppearance.of(appearance.token))
        }
    }

    @Test
    fun shouldReadATokenWhateverCaseAndSpacingItWasStoredWith() {
        assertEquals(UiAppearance.DARK, UiAppearance.of(" DARK "))
    }

    @Test
    fun shouldFollowTheSystemBeforeAnythingHasBeenChosen() = runTest {
        val state = AppearanceState(TestScope(StandardTestDispatcher(testScheduler)), RecordingStore())

        assertEquals(UiAppearance.SYSTEM, state.appearance.value)
    }

    @Test
    fun shouldRestoreTheChoiceMadeInAPreviousSession() = runTest {
        val store = RecordingStore()
        store.stored = UiAppearance.DARK.token
        val state = AppearanceState(this, store)

        state.restore()
        testScheduler.advanceUntilIdle()

        assertEquals(UiAppearance.DARK, state.appearance.value)
    }

    // The interface has to change under the finger, not after a disk round trip: the value is
    // readable before the write has run at all.
    @Test
    fun shouldSwitchBeforeTheWriteHasLanded() = runTest {
        val store = RecordingStore()
        val state = AppearanceState(this, store)

        state.choose(UiAppearance.LIGHT)

        assertEquals(UiAppearance.LIGHT, state.appearance.value)
        testScheduler.advanceUntilIdle()
        assertEquals(listOf(AppearanceState.APPEARANCE_KEY to "light"), store.written)
    }

    // A browser needs `color-scheme` on the document on a FIRST visit too, not only after a
    // choice -- otherwise the page furniture stays light under a dark system setting.
    @Test
    fun shouldTellThePlatformTheAppearanceAppliesEvenWhenNothingWasStored() = runTest {
        val store = RecordingStore()
        val state = AppearanceState(this, store)

        state.restore()
        testScheduler.advanceUntilIdle()

        assertEquals(listOf(AppearanceState.APPEARANCE_KEY to "system"), store.applied)
    }

    // Storing the RESOLUTION instead of the PREFERENCE would freeze "follow the system" into
    // whichever side happened to be showing, and nothing would report an error.
    @Test
    fun shouldNotTurnFollowingTheSystemIntoAFixedChoiceWhenStoredAndReadBack() = runTest {
        val store = RecordingStore()
        val state = AppearanceState(this, store)

        state.choose(UiAppearance.SYSTEM)
        testScheduler.advanceUntilIdle()
        val restored = AppearanceState(this, store)
        restored.restore()
        testScheduler.advanceUntilIdle()

        assertEquals(UiAppearance.SYSTEM, restored.appearance.value)
        assertTrue(restored.appearance.value.isDark(systemDark = true))
        assertFalse(restored.appearance.value.isDark(systemDark = false))
    }

    @Test
    fun shouldKeepWorkingWhenThereIsNowhereToPersistTo() = runTest {
        val state = AppearanceState(this, InMemoryPreferenceStore())

        state.choose(UiAppearance.DARK)
        testScheduler.advanceUntilIdle()

        assertEquals(UiAppearance.DARK, state.appearance.value)
    }

    @Test
    fun shouldSeparateOnePreferenceFromAnotherByKey() = runTest {
        val store = InMemoryPreferenceStore()
        val appearance = AppearanceState(this, store)
        val other = AppearanceState(this, store, key = "app.other")

        appearance.choose(UiAppearance.DARK)
        testScheduler.advanceUntilIdle()
        other.restore()
        testScheduler.advanceUntilIdle()

        assertEquals(UiAppearance.DARK, appearance.appearance.value)
        assertEquals(UiAppearance.SYSTEM, other.appearance.value)
    }
}
