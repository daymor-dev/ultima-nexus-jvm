/*
 * Copyright (C) 2025 daymor.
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

import androidx.compose.runtime.Immutable

/**
 * The choices a relationship picker offers, and where loading them stands.
 *
 * Both travel together so a picker can never show a list without also knowing whether that list is current: an empty
 * dropdown means "there are no records" only when [load] is [LoadState.Idle]. While a load is in flight or after it
 * failed the previous choices are kept, so retrying a failed load does not blank a dropdown the person was about to
 * use.
 *
 * ```kotlin
 * val choices by state.artistOptions.collectAsState()
 *
 * when (val load = choices.load) {
 *     is LoadState.Failed -> TextButton(onClick = state::loadArtistOptions) { Text(load.message()) }
 *     else -> choices.options.forEach { option -> DropdownMenuItem(text = { Text(option.label) }, onClick = {}) }
 * }
 * ```
 *
 * @property options the choices offered, in the order the source supplied them.
 * @property load whether the choices are settled, being loaded, or failed to load.
 */
// Immutable rather than a data class: a List component makes Compose treat the type as unstable.
// The constructor is private so every route in copies the caller's list, which is what makes the
// promise true rather than merely asserted.
@Immutable
public class PickerOptions private constructor(public val options: List<PickerOption>, public val load: LoadState) {

    /**
     * The same choices, marked as being reloaded.
     *
     * @return the choices with a load in flight.
     */
    public fun loading(): PickerOptions = PickerOptions(options, LoadState.Loading)

    /**
     * The same choices, marked as having failed to reload.
     *
     * @param failure why the load failed.
     * @return the choices carrying the failure.
     */
    public fun failed(failure: LoadState.Failed): PickerOptions = PickerOptions(options, failure)

    /**
     * Whether [other] offers the same choices in the same load state.
     *
     * Compose skips a recomposition only when a value compares equal, so a freshly built but identical instance must
     * not read as a change.
     *
     * @param other the instance to compare with.
     * @return whether both offer the same choices in the same state.
     */
    override fun equals(other: Any?): Boolean {

        if (this === other) {
            return true
        }
        return other is PickerOptions && options == other.options && load == other.load
    }

    /**
     * The hash of the choices and their load state.
     *
     * @return the hash code.
     */
    override fun hashCode(): Int = 31 * options.hashCode() + load.hashCode()

    /**
     * A description for a log or a test failure.
     *
     * @return the rendered choices and load state.
     */
    override fun toString(): String = "PickerOptions(options=$options, load=$load)"

    public companion object {

        /** No choices, and nothing loading: the state before the first load. */
        public val None: PickerOptions = PickerOptions(emptyList(), LoadState.Idle)

        /**
         * Settled choices.
         *
         * @param options the choices to offer; copied, so later changes to the list are not seen.
         * @return the settled choices.
         */
        public fun of(options: List<PickerOption>): PickerOptions = PickerOptions(options.toList(), LoadState.Idle)
    }
}
