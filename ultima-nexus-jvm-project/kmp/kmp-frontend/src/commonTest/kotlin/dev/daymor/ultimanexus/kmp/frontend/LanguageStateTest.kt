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
import kotlin.test.assertNull
import kotlinx.coroutines.test.runTest

/** Unit tests for [UiLanguage] and [LanguageState]. */
class LanguageStateTest {

    private val english = UiLanguage("en", "English")
    private val french = UiLanguage("fr", "Français")
    private val japanese = UiLanguage("ja", "日本語")
    private val offered = listOf(english, french, japanese)

    @Test
    fun shouldStartInThePlatformLanguageWhenNothingHasBeenChosen() = runTest {
        val state = LanguageState(this, offered, InMemoryPreferenceStore(), "ja-JP")

        assertEquals(japanese, state.language.value)
    }

    // A regional variant the app does not distinguish must resolve to the language it has, not fall
    // past it to the first offered: fr-CA and fr-FR are both French here.
    @Test
    fun shouldMatchOnThePrimarySubtagSoARegionalVariantStillResolves() {
        assertEquals(french, UiLanguage.of(offered, "fr-CA"))
        assertEquals(french, UiLanguage.of(offered, "fr_FR"))
        assertEquals(french, UiLanguage.of(offered, "FR"))
    }

    @Test
    fun shouldFallBackToTheFirstOfferedWhenThePlatformLanguageIsNotShipped() {
        assertEquals(english, UiLanguage.of(offered, "de-DE"))
        assertEquals(english, UiLanguage.of(offered, null))
    }

    @Test
    fun shouldAnswerNothingWhenTheApplicationOffersNoLanguage() {
        assertNull(UiLanguage.of(emptyList(), "en"))
    }

    @Test
    fun shouldRestoreTheChoiceMadeInAPreviousSession() = runTest {
        val store = InMemoryPreferenceStore()
        store.write(LanguageState.LANGUAGE_KEY, japanese.tag)
        val state = LanguageState(this, offered, store, "en-GB")

        state.restore()
        testScheduler.advanceUntilIdle()

        assertEquals(japanese, state.language.value)
    }

    // The stored choice must win over the device, or somebody reading the app in a second language
    // is dragged back every launch.
    @Test
    fun shouldPreferTheStoredChoiceOverThePlatformLanguage() = runTest {
        val store = InMemoryPreferenceStore()
        val state = LanguageState(this, offered, store, "en-GB")

        state.choose(french)
        testScheduler.advanceUntilIdle()
        val restored = LanguageState(this, offered, store, "en-GB")
        restored.restore()
        testScheduler.advanceUntilIdle()

        assertEquals(french, restored.language.value)
    }

    @Test
    fun shouldSwitchBeforeTheWriteHasLanded() = runTest {
        val state = LanguageState(this, offered, InMemoryPreferenceStore(), "en")

        state.choose(japanese)

        assertEquals(japanese, state.language.value)
    }

    // The document's language has to be set on a first visit too, not only after a choice, or a
    // screen reader pronounces the page in the wrong accent.
    @Test
    fun shouldTellThePlatformTheLanguageAppliesEvenWhenNothingWasStored() = runTest {
        val store = RecordingStore()
        val state = LanguageState(this, offered, store, "ja-JP")

        state.restore()
        testScheduler.advanceUntilIdle()

        assertEquals(listOf(LanguageState.LANGUAGE_KEY to "ja"), store.applied)
    }

    // The payoff of one shared seam: an app persisting both preferences needs one store per
    // platform, and the two must not collide in it.
    @Test
    fun shouldShareOneStoreWithTheAppearanceWithoutEitherOverwritingTheOther() = runTest {
        val store = InMemoryPreferenceStore()
        val languages = LanguageState(this, offered, store, "en")
        val appearance = AppearanceState(this, store)

        languages.choose(japanese)
        appearance.choose(UiAppearance.DARK)
        testScheduler.advanceUntilIdle()

        val restoredLanguage = LanguageState(this, offered, store, "en")
        val restoredAppearance = AppearanceState(this, store)
        restoredLanguage.restore()
        restoredAppearance.restore()
        testScheduler.advanceUntilIdle()

        assertEquals(japanese, restoredLanguage.language.value)
        assertEquals(UiAppearance.DARK, restoredAppearance.appearance.value)
    }

    /** A store that records what it was told, so `applied` can be asserted. */
    private class RecordingStore : PreferenceStore {

        val applied: MutableList<Pair<String, String>> = mutableListOf()
        private val held: MutableMap<String, String> = mutableMapOf()

        override suspend fun read(key: String): String? = held[key]

        override suspend fun write(key: String, value: String) {
            held[key] = value
        }

        override suspend fun applied(key: String, value: String) {
            applied += key to value
        }
    }
}
