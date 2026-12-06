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

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription

/**
 * The light/dark appearance menu, for the top bar beside the language switcher.
 *
 * A menu of three rather than a two-state switch, because [UiAppearance.SYSTEM] is a real choice: a toggle cannot
 * express "follow the device" once either side has been pressed, and somebody whose device changes at sunset expects
 * the app to follow.
 *
 * ```kotlin
 * AppearanceMenu(current = appearance, onChoose = state::choose)
 * ```
 *
 * @param current the appearance in use, announced as the control's state.
 * @param onChoose invoked with the appearance picked.
 * @param modifier applied to the button.
 * @see AppearanceState
 * @author Malcolm Rozé
 * @since 0.9.0
 */
@Composable
public fun AppearanceMenu(current: UiAppearance, onChoose: (UiAppearance) -> Unit, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    val currentLabel = uiText(current.label)
    val selectedLabel = uiText(UiText.APPEARANCE_SELECTED)
    val notSelectedLabel = uiText(UiText.APPEARANCE_NOT_SELECTED)

    Box(modifier = modifier) {
        IconButton(
            onClick = { open = true },
            // The control's name is "Appearance" and its state is the choice in use, announced
            // separately so the name stays stable as the state changes -- a name that became
            // "Dark" would break both the mental model and voice control, which needs the
            // visible word to address the control.
            modifier = Modifier.semantics { stateDescription = currentLabel }.pointerCursor(),
        ) {
            Icon(imageVector = UiIcons.Appearance, contentDescription = uiText(UiText.APPEARANCE))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            UiAppearance.entries.forEach { appearance ->
                val label = uiText(appearance.label)
                DropdownMenuItem(
                    text = {
                        Text(
                            text = label,
                            color =
                                if (appearance == current) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                        )
                    },
                    onClick = {
                        open = false
                        onChoose(appearance)
                    },
                    // Which entry is active has to be announced, not only coloured: colour alone
                    // is the one signal a screen reader and a colour-blind reader both miss.
                    modifier =
                        Modifier.semantics {
                                stateDescription = if (appearance == current) selectedLabel else notSelectedLabel
                            }
                            .pointerCursor(),
                )
            }
        }
    }
}

/** The catalogue entry naming an appearance, so the menu and its state read the same words. */
internal val UiAppearance.label: UiText
    get() =
        when (this) {
            UiAppearance.SYSTEM -> UiText.APPEARANCE_SYSTEM
            UiAppearance.LIGHT -> UiText.APPEARANCE_LIGHT
            UiAppearance.DARK -> UiText.APPEARANCE_DARK
        }
