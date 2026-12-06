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

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex

/**
 * The link that lets a keyboard user pass the bars of a screen (WCAG 2.2 SC 2.4.1, Bypass Blocks).
 *
 * Every screen that draws the application's chrome (the language, appearance and account controls) has one, placed
 * first in its Tab order, so a keyboard user does not cross the chrome on every screen. The application shell uses it,
 * and so should the screens outside the shell (sign-in, registration, recovery); [SkipLinkFrame] is the whole of it for
 * those.
 *
 * It is always focusable, whatever the input mode, and is the first control placed, so the first Tab reaches it on
 * every target. A rule that made it unfocusable in touch mode looked equivalent but failed on Android: the mode there
 * changes only when the system leaves touch mode, which happens after the key that starts the focus search, so the link
 * was skipped and the first Tab landed on the language button; desktop and the browser switch the mode before the key
 * is dispatched, which hid the difference. Until it has focus while the keyboard is in use the link is one transparent,
 * clipped density-independent pixel at the very corner of the place it is given, still in the semantics tree for a
 * screen reader, still inside the window (a node placed outside it is not offered to an accessibility service), and
 * neither drawn nor under a finger. It is drawn, moved clear of the system bars, as soon as both hold, in whichever
 * order they come. Activating it (Enter, or a click) moves focus to the first control inside [target].
 *
 * Being first in placement order is not enough on Android. A Tab with nothing focused makes the view system ask the
 * window to restore its default focus, which reaches Compose as a request in the Down direction, and Compose then picks
 * the control nearest the top start corner by position, not the first one placed (the one-dimensional search of Tab and
 * Shift+Tab is the only one that follows placement). The hidden link therefore sits exactly in that corner, so it is
 * the nearest control by position as well, and it is a layout rule: place it at [Alignment.TopStart] (or let
 * [SkipLinkFrame] do it), never at the centre or behind a bar's padding.
 *
 * ```kotlin
 * val content = remember { FocusRequester() }
 * Box {
 *     SkipToContentLink(content, Modifier.align(Alignment.TopStart))
 *     Column {
 *         MyBars()
 *         Box(Modifier.skipTarget(content)) { MyContent() }
 *     }
 * }
 * ```
 *
 * @param target the requester of the content, installed on it with [skipTarget].
 * @param modifier places the link; compose it before the bars so it is the first stop.
 * @see SkipLinkFrame
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
public fun SkipToContentLink(target: FocusRequester, modifier: Modifier = Modifier) {
    var focused by remember { mutableStateOf(false) }
    val inputMode = LocalInputModeManager.current
    val revealed = focused && inputMode.inputMode == InputMode.Keyboard

    val placement = if (revealed) Modifier.windowInsetsPadding(WindowInsets.safeDrawing).padding(8.dp) else Modifier

    Box(modifier = modifier.zIndex(1f).then(placement)) {
        Button(
            onClick = { target.requestFocus() },
            modifier =
                (if (revealed) Modifier else Modifier.size(1.dp))
                    .onFocusChanged { focused = it.isFocused }
                    .pointerCursor(),
            colors =
                if (revealed) {
                    ButtonDefaults.buttonColors()
                } else {
                    ButtonDefaults.buttonColors(containerColor = Color.Transparent, contentColor = Color.Transparent)
                },
        ) {
            Text(uiText(UiText.SKIP_TO_CONTENT))
        }
    }
}

/**
 * Marks the content a [SkipToContentLink] leads to.
 *
 * The content is a focus group, so Tab stays inside it before leaving, and the link focuses its first control.
 *
 * @param target the requester given to the link.
 * @return this modifier with the requester and the focus group.
 */
public fun Modifier.skipTarget(target: FocusRequester): Modifier = focusRequester(target).focusGroup()

/**
 * A screen with bars above its content and the skip link in front of both.
 *
 * For the screens outside the application shell that still draw the chrome: put the sign-in, registration or recovery
 * screen in the `signedOut` slot of the session gate inside it, so that a keyboard user gets the same first Tab stop as
 * in the signed-in shell, and Enter moves to the first field.
 *
 * ```kotlin
 * SessionGate(
 *     session = session,
 *     wait = { Text("...") },
 *     signedOut = { reason ->
 *         SkipLinkFrame(bars = { TopAppBar(title = { Text("Tickets") }, actions = { LanguageMenu(...) }) }) {
 *             SignInScreen(session, reason)
 *         }
 *     },
 * ) { viewer -> TicketsNavigation(viewer) }
 * ```
 *
 * @param bars the chrome drawn above the content (the language and appearance menus).
 * @param modifier applied to the frame.
 * @param content the screen; the link focuses its first control.
 */
@Composable
public fun SkipLinkFrame(bars: @Composable () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val target = remember { FocusRequester() }

    Box(modifier = modifier.fillMaxSize()) {
        SkipToContentLink(target, Modifier.align(Alignment.TopStart))
        Column(modifier = Modifier.fillMaxSize()) {
            bars()
            Box(modifier = Modifier.weight(1f).fillMaxWidth().skipTarget(target)) { content() }
        }
    }
}
