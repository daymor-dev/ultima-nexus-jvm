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

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlin.test.Test

/**
 * Composes the choice chip headless, the only place the semantics an accessibility bridge reads can be asserted without
 * a device or a browser.
 *
 * Each test names a behaviour whose reversal fails it: a chip whose chosen state is only a colour is silent to a screen
 * reader, and a chip whose state does not follow the choice announces the wrong one.
 */
@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
class FilterChoiceChipUiTest {

    @Test
    fun shouldStateTheChosenAndTheNotChosenChipInTheAccessibilityTree() = runComposeUiTest {
        setContent {
            FilterChoiceChip(selected = true, onClick = {}, label = "Ready", modifier = Modifier.testTag("on"))
            FilterChoiceChip(selected = false, onClick = {}, label = "Failed", modifier = Modifier.testTag("off"))
        }

        onNodeWithTag("on").assertIsSelected().assertIsOn()
        onNodeWithTag("off").assertIsNotSelected().assertIsOff()
    }

    @Test
    fun shouldFollowTheChoiceWhenTheChipIsPressed() = runComposeUiTest {
        setContent {
            var chosen by remember { mutableStateOf(false) }

            FilterChoiceChip(
                selected = chosen,
                onClick = { chosen = !chosen },
                label = "In progress",
                modifier = Modifier.testTag("chip"),
            )
        }

        onNodeWithTag("chip").assertIsNotSelected().assertIsOff()
        onNodeWithTag("chip").performClick()
        onNodeWithTag("chip").assertIsSelected().assertIsOn()
        onNodeWithTag("chip").performClick()
        onNodeWithTag("chip").assertIsNotSelected().assertIsOff()
    }
}
