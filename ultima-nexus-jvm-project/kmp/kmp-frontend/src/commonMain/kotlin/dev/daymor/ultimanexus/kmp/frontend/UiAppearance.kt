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
 * Which appearance the interface is drawn in, as a person chose it.
 *
 * Three states rather than a `Boolean`, because [SYSTEM] is a real choice and not the absence of one: somebody whose
 * device switches at sunset expects the app to follow it, and a two-state toggle cannot express that once either side
 * has been picked. A `Boolean` also cannot be stored honestly — "false" and "never chose" become the same value, so the
 * system preference is lost on the first write.
 *
 * This is the client-side peer of the server's `dev.daymor.ultimanexus.jvm.application.contract.ui.UiColorScheme`: that
 * one decides what an application ships as its default, this one what a person picked on top of it.
 *
 * ```kotlin
 * val dark = appearance.isDark(systemDark = isSystemInDarkTheme())
 * ```
 *
 * @see AppearanceState
 * @author Malcolm Rozé
 * @since 0.9.0
 */
public enum class UiAppearance {

    /** Follow the operating system, switching whenever it does. */
    SYSTEM,

    /** Always draw the light palette, whatever the system says. */
    LIGHT,

    /** Always draw the dark palette, whatever the system says. */
    DARK;

    /**
     * Whether the dark palette applies, given what the system currently reports.
     *
     * The system value is a parameter rather than read here, because reading it is platform work that only the
     * composition can do — and passing it keeps this type testable without a composition at all.
     *
     * @param systemDark whether the operating system is currently in dark mode.
     * @return `true` when the dark palette should be drawn.
     */
    public fun isDark(systemDark: Boolean): Boolean =
        when (this) {
            SYSTEM -> systemDark
            LIGHT -> false
            DARK -> true
        }

    /** How the choice is persisted and sent to a server. */
    public val token: String
        get() = name.lowercase()

    public companion object {

        /**
         * The appearance a stored token names.
         *
         * Unknown and absent tokens both answer [SYSTEM], because a preference that cannot be understood is not a
         * reason to override the operating system — and a value written by a newer version must not crash an older one.
         *
         * @param token the persisted token, or `null` when nothing was stored.
         * @return the appearance it names, or [SYSTEM].
         */
        public fun of(token: String?): UiAppearance =
            entries.firstOrNull { it.token.equals(token?.trim(), ignoreCase = true) } ?: SYSTEM
    }
}
