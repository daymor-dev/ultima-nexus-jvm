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

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Which language the app is in, and how that changes.
 *
 * The chosen language is persisted, because somebody who sets the app to Japanese has stated a preference rather than
 * made a one-off request — asking again every launch is the defect that makes a switcher feel broken.
 *
 * Until something has been chosen the platform's own language is used, falling back to the first offered. That
 * detection is never allowed to trap: the menu is reachable from every screen, so somebody whose device is in a
 * language they do not read can always get out.
 *
 * It shares [PreferenceStore] with [AppearanceState], so an app persisting both has one store implementation per
 * platform rather than one per preference per platform.
 *
 * ```kotlin
 * val languages = LanguageState(scope, offered, BrowserPreferenceStore(), browserLanguage())
 * languages.restore()
 * ```
 *
 * @param scope the lifecycle-bound scope the store is read and written on.
 * @param offered the languages the application ships, in the order they are shown.
 * @param store where the choice is kept; forgets by default.
 * @param platformLanguage the device's own language tag, or `null` where it cannot be read.
 * @param key the preference name, so an app can namespace its preferences.
 * @see UiLanguage
 * @author Malcolm Rozé
 * @since 0.9.0
 */
public class LanguageState(
    private val scope: CoroutineScope,
    public val offered: List<UiLanguage>,
    private val store: PreferenceStore = InMemoryPreferenceStore(),
    private val platformLanguage: String? = null,
    private val key: String = LANGUAGE_KEY,
) {

    private val mutableLanguage = MutableStateFlow(UiLanguage.of(offered, platformLanguage))

    /** The language the app is currently drawn in, or `null` when none is offered. */
    public val language: StateFlow<UiLanguage?> = mutableLanguage.asStateFlow()

    /**
     * Restores the language chosen in a previous session.
     *
     * [PreferenceStore.applied] is called with whatever the language resolves to, including the platform default nobody
     * chose — the document's language has to be set on a first visit too, not only after a choice, or a screen reader
     * pronounces the page wrongly.
     *
     * @return the job doing the restore, so a caller can await it before first paint.
     */
    public fun restore(): Job =
        scope.launch {
            val stored = store.read(key)

            if (stored != null) {
                mutableLanguage.value = UiLanguage.of(offered, stored)
            }
            mutableLanguage.value?.let { store.applied(key, it.tag) }
        }

    /**
     * Switches the app to a language and remembers the choice.
     *
     * The state is set before the write, so the interface changes under the finger rather than after a disk round trip.
     * A failed write costs the preference next launch, never the switch itself.
     *
     * @param chosen the language to switch to.
     * @return the job doing the write.
     */
    public fun choose(chosen: UiLanguage): Job {
        mutableLanguage.value = chosen

        return scope.launch {
            store.write(key, chosen.tag)
            store.applied(key, chosen.tag)
        }
    }

    public companion object {

        /** The key the language is stored under when none is named. */
        public const val LANGUAGE_KEY: String = "ultima-nexus.language"
    }
}
