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

/**
 * Where a small interface preference is kept between sessions.
 *
 * An interface rather than an `expect class`: an `expect` would force an `actual` onto every target the shared source
 * set compiles to, including ones with nowhere to write, and the set of targets is the consumer's choice rather than
 * this module's.
 *
 * One store serves every preference, keyed by name — an app that persists both an appearance and a language has one
 * implementation per platform, not one per preference per platform. Keys are namespaced by the caller.
 *
 * <p>
 * Implementations must never throw. A browser in private mode throws on the `localStorage` accessor itself, and a
 * preference is never worth taking an app down for: a read that cannot answer returns `null`, and a write that cannot
 * land is forgotten. [InMemoryPreferenceStore] is the null object for targets with no storage and for tests. </p>
 *
 * ```kotlin
 * val appearance = UiAppearance.of(store.read("app.appearance"))
 * ```
 *
 * @see AppearanceState
 * @author Malcolm Rozé
 * @since 0.9.0
 */
public interface PreferenceStore {

    /**
     * The value stored under a key, or `null` when none is.
     *
     * @param key the namespaced preference name.
     * @return what was stored, or `null` when nothing was or it cannot be read.
     */
    public suspend fun read(key: String): String?

    /**
     * Records a value under a key.
     *
     * @param key the namespaced preference name.
     * @param value what to remember.
     */
    public suspend fun write(key: String, value: String)

    /**
     * Tells the platform a preference now applies.
     *
     * Called whenever the value changes, including when it is first resolved at launch — not only when a choice is
     * stored. It exists because some platforms hold interface state outside the app's own tree: a browser needs
     * `color-scheme` on the document so the scrollbars and form controls match, which no composable can set. Most
     * platforms have nothing to do.
     *
     * @param key the namespaced preference name.
     * @param value the value now in use.
     */
    public suspend fun applied(key: String, value: String) {
        // Nothing to tell on a platform whose interface state lives entirely in the app's own tree.
    }
}

/**
 * A store that forgets when the app does.
 *
 * The default, so a state holder is usable with no platform wiring at all — in a test, a preview, or on a target that
 * has nowhere to persist to.
 *
 * ```kotlin
 * val state = AppearanceState(scope, InMemoryPreferenceStore())
 * ```
 *
 * @author Malcolm Rozé
 * @since 0.9.0
 */
public class InMemoryPreferenceStore : PreferenceStore {

    private val held: MutableMap<String, String> = mutableMapOf()

    override suspend fun read(key: String): String? = held[key]

    override suspend fun write(key: String, value: String) {
        held[key] = value
    }
}
