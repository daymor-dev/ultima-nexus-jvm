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

import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon

/**
 * Shows the pointing hand over an element that can be clicked, while it can be.
 *
 * Compose draws the web and desktop targets itself, so a clickable element does not inherit the browser's `cursor:
 * pointer`: a Material button keeps the arrow, and a page reads as inert under the mouse. Compose offers no global
 * default for clickable elements, so each one asks for the hand — every generated screen does, and an application's own
 * screens should too. A disabled element keeps the arrow: the hand would promise a click that does nothing. On touch
 * platforms there is no pointer and this does nothing.
 *
 * ```kotlin
 * TextButton(onClick = onSave, enabled = ready, modifier = Modifier.pointerCursor(ready)) { Text("Save") }
 * ```
 *
 * A child that asks for its own cursor wins over this one, which is right for a button inside a row — and wrong for a
 * read-only text field that opens a menu, whose inner text field asks for the text caret. Such an element passes
 * [overrideDescendants].
 *
 * @param enabled whether the element can be clicked right now.
 * @param overrideDescendants whether the hand also replaces the cursor its children ask for.
 * @return this modifier, showing the hand over the element when it is enabled.
 */
public fun Modifier.pointerCursor(enabled: Boolean = true, overrideDescendants: Boolean = false): Modifier =
    if (enabled) this.pointerHoverIcon(PointerIcon.Hand, overrideDescendants) else this
