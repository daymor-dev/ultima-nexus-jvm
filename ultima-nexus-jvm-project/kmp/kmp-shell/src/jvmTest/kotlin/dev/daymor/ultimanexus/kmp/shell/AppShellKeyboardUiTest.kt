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

package dev.daymor.ultimanexus.kmp.shell

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import dev.daymor.ultimanexus.kmp.frontend.UiAppearance
import dev.daymor.ultimanexus.kmp.frontend.ViewerRoles
import kotlin.test.Test
import kotlinx.serialization.Serializable

/**
 * Composes the shell headless and drives it with the keyboard, the only place the Tab order and the focus a skip link
 * moves can be asserted without a browser or a device.
 *
 * Each test names a behaviour whose reversal fails it: without the link a keyboard user crosses the language,
 * appearance and account controls on every screen (WCAG 2.2 SC 2.4.1), a link that does not move focus is a dead
 * control, and a title that is not a heading is not in a screen reader's list of headings.
 *
 * The input mode is a fixed stand-in, so a test says whether the keyboard or a finger is in use. In a window lower than
 * 480dp the bars give way to the content: the tab bar loses its labels and the top bar slides away on scroll, neither
 * of which happens in a taller one.
 */
@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
class AppShellKeyboardUiTest {

    private val skipLink = "Skip to content"

    @Serializable data object Home

    @Serializable data object Settings

    private class FixedInputMode(mode: InputMode) : InputModeManager {

        override var inputMode: InputMode by mutableStateOf(mode)

        override fun requestInputMode(inputMode: InputMode): Boolean = false
    }

    private val tabs = listOf(ShellTab(Home, "Home"), ShellTab(Settings, "Settings"))

    @Composable
    private fun Shell(
        barsVisible: Boolean = true,
        inputMode: FixedInputMode = FixedInputMode(InputMode.Keyboard),
        height: Dp = 700.dp,
    ) {
        val navController = rememberNavController()

        CompositionLocalProvider(LocalInputModeManager provides inputMode) {
            Box(Modifier.height(height)) { Frame(navController, barsVisible) }
        }
    }

    @Composable
    private fun Frame(navController: NavHostController, barsVisible: Boolean) {
        AppShell(
            navController = navController,
            startDestination = Home,
            title = "Tickets",
            tabs = tabs,
            viewer = ViewerRoles.empty(),
            language = null,
            offeredLanguages = emptyList(),
            onChooseLanguage = {},
            appearance = UiAppearance.SYSTEM,
            onChooseAppearance = {},
            barsVisible = { barsVisible },
            actions = { Button(onClick = {}, modifier = Modifier.testTag("action")) { Text("Account") } },
        ) {
            composable<Home> {
                Column(Modifier.fillMaxSize().testTag("list").verticalScroll(rememberScrollState())) {
                    Button(onClick = {}, modifier = Modifier.testTag("content")) { Text("First row") }
                    repeat(40) { row -> Text("Row $row", Modifier.height(48.dp)) }
                }
            }
            composable<Settings> { Text("Settings screen") }
        }
    }

    private fun ComposeUiTest.tab() = onRoot().performKeyInput { pressKey(Key.Tab) }

    @Test
    fun shouldMakeTheSkipLinkTheFirstStopOfTheTabOrder() = runComposeUiTest {
        setContent { Shell() }

        onNodeWithText(skipLink).assertWidthIsEqualTo(1.dp)
        tab()

        onNodeWithText(skipLink).assertIsFocused().assertWidthIsAtLeast(48.dp)
        onNodeWithTag("action").assertIsNotFocused()
    }

    @Test
    fun shouldNeverDrawTheSkipLinkInTouchMode() = runComposeUiTest {
        setContent { Shell(inputMode = FixedInputMode(InputMode.Touch)) }

        onNodeWithText(skipLink).assertWidthIsEqualTo(1.dp)
        tab()

        onNodeWithText(skipLink).assertWidthIsEqualTo(1.dp)
    }

    @Test
    fun shouldReachTheSkipLinkWithTheFirstTabWhileTheModeStillSaysTouchAndDrawItWhenItChanges() = runComposeUiTest {
        // Android leaves touch mode only after the key that starts the focus search, so the link has to take focus
        // first and be drawn when the mode follows.
        val mode = FixedInputMode(InputMode.Touch)
        setContent { Shell(inputMode = mode) }

        tab()

        onNodeWithText(skipLink).assertIsFocused().assertWidthIsEqualTo(1.dp)
        mode.inputMode = InputMode.Keyboard
        waitForIdle()
        onNodeWithText(skipLink).assertIsFocused().assertWidthIsAtLeast(48.dp)
    }

    @Test
    fun shouldKeepTheSkipLinkInTheSemanticsTreeInsideTheWindowWhileHidden() = runComposeUiTest {
        setContent { Shell(inputMode = FixedInputMode(InputMode.Touch)) }

        onNodeWithText(skipLink).assertExists().assertIsDisplayed()
    }

    @Test
    fun shouldDropTheTabLabelsAndKeepTheirNamesInAWindowLowerThan480dp() = runComposeUiTest {
        setContent { Shell(height = 400.dp) }

        onNodeWithText("Settings").assertDoesNotExist()
        onNodeWithContentDescription("Settings").assertExists()
    }

    @Test
    fun shouldKeepTheLabelledTabBarInATallerWindow() = runComposeUiTest {
        setContent { Shell(height = 700.dp) }

        onNodeWithText("Settings").assertIsDisplayed()
    }

    @Test
    fun shouldSlideTheTopBarAwayWhenTheContentScrollsInAWindowLowerThan480dp() = runComposeUiTest {
        setContent { Shell(height = 400.dp) }

        onNodeWithText("Tickets").assertIsDisplayed()
        onNodeWithTag("list").performTouchInput { swipeUp() }
        waitForIdle()

        onNodeWithText("Tickets").assertIsNotDisplayed()
    }

    @Test
    fun shouldKeepTheTopBarWhenTheContentScrollsInATallerWindow() = runComposeUiTest {
        setContent { Shell(height = 700.dp) }

        onNodeWithTag("list").performTouchInput { swipeUp() }
        waitForIdle()

        onNodeWithText("Tickets").assertIsDisplayed()
    }

    @Test
    fun shouldMoveFocusToTheContentWhenTheSkipLinkIsActivated() = runComposeUiTest {
        setContent { Shell() }

        tab()
        onNodeWithText(skipLink).performKeyInput { pressKey(Key.Enter) }
        waitForIdle()

        onNodeWithTag("content").assertIsFocused()
        onNodeWithTag("action").assertIsNotFocused()
    }

    @Test
    fun shouldDrawNoSkipLinkWhereThereAreNoBarsToSkip() = runComposeUiTest {
        setContent { Shell(barsVisible = false) }

        onNodeWithText(skipLink).assertDoesNotExist()
    }

    @Test
    fun shouldMarkTheTitleOfTheTopBarAsAHeading() = runComposeUiTest {
        setContent { Shell() }

        onNode(
                hasText("Tickets") and SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading),
                useUnmergedTree = true,
            )
            .assertExists()
    }
}
