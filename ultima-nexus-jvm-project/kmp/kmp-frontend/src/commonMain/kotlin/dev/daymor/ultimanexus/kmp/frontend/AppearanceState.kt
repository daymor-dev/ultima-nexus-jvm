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
 * Which appearance the app is in, and how that changes.
 *
 * The choice is persisted, because somebody who sets the app to dark has stated a preference rather than made a one-off
 * request — asking again every launch is the defect that makes a switcher feel broken.
 *
 * Until something has been chosen the value is [UiAppearance.SYSTEM], so a first run follows the operating system. That
 * is a real stored state once picked: a person who sets the app to light while the device is dark keeps light.
 *
 * ```kotlin
 * val appearance = AppearanceState(scope, BrowserPreferenceStore())
 * appearance.restore()
 *
 * CompositionLocalProvider(LocalAppearance provides appearance) {
 *
 *     AppTheme { MyNavHost() }
 * }
 * ```
 *
 * @param scope the lifecycle-bound scope the store is read and written on.
 * @param store where the choice is kept; forgets by default.
 * @param key the preference name, so an app with several stores can namespace them.
 * @see UiAppearance
 * @author Malcolm Rozé
 * @since 0.9.0
 */
public class AppearanceState(
    private val scope: CoroutineScope,
    private val store: PreferenceStore = InMemoryPreferenceStore(),
    private val key: String = APPEARANCE_KEY,
) {

    private val mutableAppearance = MutableStateFlow(UiAppearance.SYSTEM)

    /** The appearance currently chosen. */
    public val appearance: StateFlow<UiAppearance> = mutableAppearance.asStateFlow()

    /**
     * Restores the appearance chosen in a previous session.
     *
     * [PreferenceStore.applied] is called with whatever the value resolves to, including the untouched default — a
     * browser needs `color-scheme` set on a first visit too, not only after a choice.
     *
     * @return the job doing the restore, so a caller can await it before first paint.
     */
    public fun restore(): Job =
        scope.launch {
            mutableAppearance.value = UiAppearance.of(store.read(key))
            store.applied(key, mutableAppearance.value.token)
        }

    /**
     * Switches the app to an appearance and remembers the choice.
     *
     * The state is set before the write, so the interface changes under the finger rather than after a disk round trip.
     * A failed write costs the preference next launch, never the switch itself.
     *
     * @param chosen the appearance to switch to.
     * @return the job doing the write.
     */
    public fun choose(chosen: UiAppearance): Job {
        mutableAppearance.value = chosen

        return scope.launch {
            store.write(key, chosen.token)
            store.applied(key, chosen.token)
        }
    }

    public companion object {

        /** The key the appearance is stored under when none is named. */
        public const val APPEARANCE_KEY: String = "ultima-nexus.appearance"
    }
}
