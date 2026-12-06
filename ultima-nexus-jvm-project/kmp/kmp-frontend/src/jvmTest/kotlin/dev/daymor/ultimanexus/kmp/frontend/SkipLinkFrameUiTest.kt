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

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test

/**
 * Composes a screen outside the application shell (a sign-in form with the appearance menu above it) headless and
 * drives it with the keyboard.
 *
 * Each test names a behaviour whose reversal fails it: without the link a keyboard user crosses the chrome on every
 * sign-in, registration and recovery screen (WCAG 2.2 SC 2.4.1); a link that does not lead to the first field is a dead
 * control; a link drawn in touch mode is a stray button; a link that waits for the keyboard mode before it can take
 * focus is skipped on Android, where the mode follows the first key.
 */
@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
class SkipLinkFrameUiTest {

    private val skipLink = "Skip to content"

    private class FixedInputMode(mode: InputMode) : InputModeManager {

        override var inputMode: InputMode by mutableStateOf(mode)

        override fun requestInputMode(inputMode: InputMode): Boolean = false
    }

    @Composable
    private fun SignIn(mode: FixedInputMode, onFocusManager: (FocusManager) -> Unit = {}) {
        onFocusManager(LocalFocusManager.current)
        CompositionLocalProvider(LocalInputModeManager provides mode) {
            SkipLinkFrame(
                bars = {
                    Row {
                        // The back arrow of a registration screen: nearer the corner than a link padded clear of it.
                        Button(onClick = {}, modifier = Modifier.padding(start = 4.dp, top = 4.dp).testTag("back")) {
                            Text("Back")
                        }
                        AppearanceMenu(current = UiAppearance.SYSTEM, onChoose = {})
                    }
                }
            ) {
                Column {
                    BasicTextField(value = "", onValueChange = {}, modifier = Modifier.testTag("username"))
                    BasicTextField(value = "", onValueChange = {}, modifier = Modifier.testTag("password"))
                }
            }
        }
    }

    private fun ComposeUiTest.tab() = onRoot().performKeyInput { pressKey(Key.Tab) }

    @Test
    fun shouldMakeTheSkipLinkTheFirstStopAndDrawItForTheKeyboard() = runComposeUiTest {
        setContent { SignIn(FixedInputMode(InputMode.Keyboard)) }

        onNodeWithText(skipLink).assertWidthIsEqualTo(1.dp)
        tab()

        onNodeWithText(skipLink).assertIsFocused().assertWidthIsAtLeast(48.dp)
    }

    @Test
    fun shouldMoveFocusToTheFirstFieldWhenTheLinkIsActivated() = runComposeUiTest {
        setContent { SignIn(FixedInputMode(InputMode.Keyboard)) }

        tab()
        onNodeWithText(skipLink).performKeyInput { pressKey(Key.Enter) }
        waitForIdle()

        onNodeWithTag("username").assertIsFocused()
        onNodeWithTag("password").assertIsNotFocused()
    }

    @Test
    fun shouldNeverDrawTheLinkInTouchMode() = runComposeUiTest {
        setContent { SignIn(FixedInputMode(InputMode.Touch)) }

        onNodeWithText(skipLink).assertWidthIsEqualTo(1.dp)
        tab()

        onNodeWithText(skipLink).assertWidthIsEqualTo(1.dp)
    }

    @Test
    fun shouldReachTheLinkWithTheFirstTabWhileTheModeStillSaysTouch() = runComposeUiTest {
        val mode = FixedInputMode(InputMode.Touch)
        setContent { SignIn(mode) }

        tab()

        onNodeWithText(skipLink).assertIsFocused().assertWidthIsEqualTo(1.dp)
        mode.inputMode = InputMode.Keyboard
        waitForIdle()
        onNodeWithText(skipLink).assertIsFocused().assertWidthIsAtLeast(48.dp)
    }

    @Test
    fun shouldReachTheLinkFromNothingWhenAControlSitsNearerTheCornerThanAPaddedLink() = runComposeUiTest {
        // Android's Tab with nothing focused asks for the window's default focus, a Down search by position; the link
        // has to win it against the back arrow.
        var focus: FocusManager? = null
        setContent { SignIn(FixedInputMode(InputMode.Keyboard)) { focus = it } }

        runOnIdle { focus!!.moveFocus(FocusDirection.Down) }

        onNodeWithText(skipLink).assertIsFocused()
        onNodeWithTag("back").assertIsNotFocused()
    }

    @Test
    fun shouldKeepTheChromeInPlacementOrderAfterTheLink() = runComposeUiTest {
        setContent { SignIn(FixedInputMode(InputMode.Keyboard)) }

        tab()
        tab()

        onNodeWithTag("back").assertIsFocused()
    }
}
