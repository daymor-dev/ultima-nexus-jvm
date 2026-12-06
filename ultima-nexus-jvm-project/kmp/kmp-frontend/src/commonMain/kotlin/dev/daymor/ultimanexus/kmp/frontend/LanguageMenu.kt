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
 * The language menu, for the top bar of every screen.
 *
 * In the bar rather than only in a settings screen, because the person who needs it is the one who cannot read the
 * current language — asking them to navigate through a settings screen written in that language to reach it is the trap
 * this control exists to avoid. Put it on the pre-sign-in screens too, so a language can be chosen before there is an
 * account.
 *
 * Each entry is labelled with its own endonym and no flag; [UiLanguage] documents why. The button is a globe, which is
 * the neutral affordance for "language options" and carries no country with it.
 *
 * ```kotlin
 * LanguageMenu(current = language, offered = state.offered, onChoose = state::choose)
 * ```
 *
 * @param current the language in use, announced as the control's state.
 * @param offered the languages to choose between.
 * @param onChoose invoked with the language picked.
 * @param modifier applied to the button.
 * @see LanguageState
 * @author Malcolm Rozé
 * @since 0.9.0
 */
@Composable
public fun LanguageMenu(
    current: UiLanguage?,
    offered: List<UiLanguage>,
    onChoose: (UiLanguage) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Returned before any state is remembered: a composable must not skip a `remember` on some
    // recompositions and not others, which is what an early return placed after one would do.
    if (offered.size < 2) {
        return
    }
    var open by remember { mutableStateOf(false) }
    val languageLabel = uiText(UiText.LANGUAGE)

    Box(modifier = modifier) {
        IconButton(
            onClick = { open = true },
            // The control's name is "Language" and its state is the language in use, announced
            // separately so the name stays stable as the state changes -- a name that became
            // "日本語" would break voice control, which needs the visible word to address it.
            modifier = Modifier.semantics { stateDescription = current?.endonym.orEmpty() }.pointerCursor(),
        ) {
            Icon(imageVector = UiIcons.Language, contentDescription = languageLabel)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            offered.forEach { language ->
                DropdownMenuItem(
                    text = {
                        Text(
                            text = language.endonym,
                            color =
                                if (language == current) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                        )
                    },
                    onClick = {
                        open = false
                        onChoose(language)
                    },
                    modifier = Modifier.pointerCursor(),
                )
            }
        }
    }
}
