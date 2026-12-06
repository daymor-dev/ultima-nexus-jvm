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

import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState

/**
 * A chip that chooses a value, with its chosen state in the accessibility tree.
 *
 * A filter or choice chip says "chosen" by colour alone, and a screen reader (and the browser's accessibility tree on
 * the web target) reads only what the semantics state. This wraps the Material filter chip and states the choice both
 * as `selected` and as a checked/unchecked toggle state, which is the pair every platform's accessibility bridge maps
 * (`aria-selected` and `aria-checked` on the web, `isChecked` on Android, the selected trait on iOS). Every chip of the
 * framework's own screens that chooses a value is this one; an application uses it for its own filters so the state is
 * never silent.
 *
 * ```kotlin
 * FilterChoiceChip(selected = tag.id in chosen, onClick = { toggle(tag.id) }, label = tag.name)
 * ```
 *
 * @param selected whether the value is chosen.
 * @param onClick toggles the value.
 * @param label the chip's text.
 * @param modifier applied to the chip.
 * @param enabled whether the chip reacts to a press.
 * @author Malcolm Rozé
 * @since 0.9.0
 */
@Composable
public fun FilterChoiceChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(text = label) },
        enabled = enabled,
        modifier =
            modifier.pointerCursor(enabled).semantics {
                this.selected = selected
                toggleableState = if (selected) ToggleableState.On else ToggleableState.Off
            },
    )
}
