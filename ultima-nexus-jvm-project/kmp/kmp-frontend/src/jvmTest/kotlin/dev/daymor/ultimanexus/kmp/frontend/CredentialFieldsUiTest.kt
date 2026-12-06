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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.AnnotatedString
import dev.daymor.ultimanexus.kmp.account.CredentialField
import dev.daymor.ultimanexus.kmp.account.CredentialForm
import dev.daymor.ultimanexus.kmp.account.CredentialFormState
import dev.daymor.ultimanexus.kmp.account.StoredLogin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Composes the credential fields headless, which is the only place the semantics a password manager reads can be
 * asserted without a device or a browser.
 *
 * Each test names a behaviour whose reversal fails it: a field without its content type is never offered a saved login,
 * a secret that is not masked shows the password on screen, a mirror that is not closed leaves a stale form in the
 * page.
 */
@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
class CredentialFieldsUiTest {

    private class Recording : PasswordManager {

        val shown = mutableMapOf<CredentialField, String>()

        val events = mutableListOf<String>()

        var onFilled: (CredentialField, String) -> Unit = { _, _ -> }

        var recalled: StoredLogin? = null

        override fun open(form: CredentialForm, onFilled: (CredentialField, String) -> Unit): CredentialMirror {
            events += "open:${form.name}"
            this.onFilled = onFilled

            return object : CredentialMirror {
                override fun update(field: CredentialField, value: String) {
                    shown[field] = value
                }

                override fun submit() {
                    events += "submit"
                }

                override fun close() {
                    events += "close"
                }
            }
        }

        override suspend fun remember(login: StoredLogin) = Unit

        override suspend fun recall(): StoredLogin? = recalled
    }

    private fun hasContentType(expected: ContentType) =
        SemanticsMatcher("has content type $expected") { node ->
            node.config.getOrNull(SemanticsProperties.ContentType) == expected
        }

    private val masked = SemanticsMatcher.keyIsDefined(SemanticsProperties.Password)

    @Test
    fun shouldCarryTheContentTypeOfEachFieldOfARegistrationForm() = runComposeUiTest {
        setContent { CredentialFields(CredentialForm.REGISTER) }

        onNodeWithTag(CredentialField.USERNAME.name).assert(hasContentType(ContentType.NewUsername))
        onNodeWithTag(CredentialField.EMAIL.name).assert(hasContentType(ContentType.EmailAddress))
        onNodeWithTag(CredentialField.NEW_PASSWORD.name).assert(hasContentType(ContentType.NewPassword))
    }

    @Test
    fun shouldCarryTheContentTypeOfASignInForm() = runComposeUiTest {
        setContent { CredentialFields(CredentialForm.SIGN_IN) }

        onNodeWithTag(CredentialField.USERNAME.name).assert(hasContentType(ContentType.Username))
        onNodeWithTag(CredentialField.CURRENT_PASSWORD.name).assert(hasContentType(ContentType.Password))
    }

    @Test
    fun shouldMarkOnlyThePasswordFieldAsAPassword() = runComposeUiTest {
        setContent { CredentialFields(CredentialForm.SIGN_IN) }

        onNodeWithTag(CredentialField.CURRENT_PASSWORD.name).assert(masked)
        onNodeWithTag(CredentialField.USERNAME.name).assert(!masked)
    }

    @Test
    fun shouldReportWhatIsTypedAndShowWhatTheStateChangesTo() = runComposeUiTest {
        var value by mutableStateOf("")

        setContent {
            CredentialTextField(
                form = CredentialForm.SIGN_IN,
                field = CredentialField.USERNAME,
                value = value,
                onValueChange = { value = it },
                modifier = Modifier.testTag("user"),
            )
        }

        onNodeWithTag("user").performTextInput("malcolm")
        waitForIdle()
        assertEquals("malcolm", value)

        runOnIdle { value = "filled-by-browser" }
        waitForIdle()
        onNodeWithTag("user")
            .assert(
                SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString("filled-by-browser"))
            )
    }

    @Test
    fun shouldKeepTheMirrorEqualToTheStateAndCloseItWithTheScreen() = runComposeUiTest {
        val manager = Recording()
        var state by mutableStateOf(CredentialFormState(CredentialForm.SIGN_IN))
        var shownForm by mutableStateOf(true)

        setContent {
            CompositionLocalProvider(LocalPasswordManager provides manager) {
                if (shownForm) {
                    rememberCredentialForm(state) { field, value -> state = state.with(field, value) }
                }
            }
        }

        assertEquals(listOf("open:SIGN_IN"), manager.events)

        runOnIdle {
            state = state.with(CredentialField.USERNAME, "malcolm").with(CredentialField.CURRENT_PASSWORD, "secret-pw")
        }
        waitForIdle()

        assertEquals("malcolm", manager.shown[CredentialField.USERNAME])
        assertEquals("secret-pw", manager.shown[CredentialField.CURRENT_PASSWORD])

        runOnIdle { manager.onFilled(CredentialField.USERNAME, "filled-by-browser") }
        waitForIdle()

        assertEquals("filled-by-browser", manager.shown[CredentialField.USERNAME])

        runOnIdle { shownForm = false }
        waitForIdle()

        assertEquals(listOf("open:SIGN_IN", "close"), manager.events)
    }

    // The screens of the round trip are composed through the real rememberCredentialForm over the real
    // ExclusiveForms, on a page that counts its forms at every call. The leaving screen is kept composed for a while
    // (as a navigation transition does) so the two screens overlap: the page must still never hold two forms.
    @Test
    fun shouldNeverPutTwoFormsInThePageAcrossSignInRegisterSignInSignOut() = runComposeUiTest {
        val page = CountingPage()
        val manager = ExclusiveFormsManager(ExclusiveForms(page, "app"))
        var screen by mutableStateOf<CredentialForm?>(CredentialForm.SIGN_IN)
        var leaving by mutableStateOf<CredentialForm?>(null)

        setContent {
            CompositionLocalProvider(LocalPasswordManager provides manager) {
                leaving?.let { form -> androidx.compose.runtime.key("leaving-$form") { Screen(form) } }
                screen?.let { form -> androidx.compose.runtime.key(form) { Screen(form) } }
            }
        }
        assertEquals(listOf("app-sign_in-1"), page.forms)

        runOnIdle {
            leaving = CredentialForm.SIGN_IN
            screen = CredentialForm.REGISTER
        }
        waitForIdle()
        assertEquals(listOf("app-register-3"), page.forms, "the register form replaced the one of the leaving screen")

        runOnIdle {
            leaving = null
            screen = CredentialForm.SIGN_IN
        }
        waitForIdle()
        assertEquals(1, page.forms.size)
        assertTrue(page.forms.single().startsWith("app-sign_in-"))

        runOnIdle { screen = null }
        waitForIdle()

        assertEquals(emptyList(), page.forms, "signing out leaves no form behind")
        assertTrue(page.liveAfter.all { it <= 1 }, "forms live after each page call: ${page.liveAfter}")
        assertTrue(
            page.log.indexOf("detach:app-sign_in-1") < page.log.indexOf("attach:app-register-3"),
            "the old form is removed before the new one is attached: ${page.log}",
        )
    }

    @Composable
    private fun Screen(form: CredentialForm) {
        rememberCredentialForm(CredentialFormState(form)) { _, _ -> }
    }

    private class ExclusiveFormsManager(private val forms: ExclusiveForms) : PasswordManager {

        override fun open(form: CredentialForm, onFilled: (CredentialField, String) -> Unit): CredentialMirror =
            forms.open(form, onFilled)

        override suspend fun remember(login: StoredLogin) = Unit

        override suspend fun recall(): StoredLogin? = null
    }

    @Test
    fun shouldFileAFormWithoutAUsernameFieldUnderTheKnownUsername() = runComposeUiTest {
        val manager = Recording()

        setContent {
            CompositionLocalProvider(LocalPasswordManager provides manager) {
                rememberCredentialForm(
                    CredentialFormState(CredentialForm.CHANGE_PASSWORD),
                    knownUsername = "malcolm",
                ) { _, _ ->
                }
            }
        }

        assertEquals("malcolm", manager.shown[CredentialField.USERNAME])
    }

    @Test
    fun shouldCommitTheAutofillContextOnlyWhenTheServerAccepted() {
        val manager = Recording()
        val calls = mutableListOf<String>()
        val handle =
            CredentialFormHandle(
                manager.open(CredentialForm.SIGN_IN) { _, _ -> },
                { calls += "commit" },
                { calls += "cancel" },
            )

        handle.submitted()
        assertTrue(calls.isEmpty(), "submitting is not acceptance")
        assertEquals(listOf("open:SIGN_IN", "submit"), manager.events)

        handle.refused()
        assertEquals(listOf("cancel"), calls)

        handle.accepted()
        assertEquals(listOf("cancel", "commit"), calls)
    }

    @Test
    fun shouldAnswerAcceptanceAndRefusalOnAPlatformWithoutAutofill() = runComposeUiTest {
        lateinit var handle: CredentialFormHandle

        setContent { handle = rememberCredentialForm(CredentialFormState(CredentialForm.SIGN_IN)) { _, _ -> } }

        runOnIdle {
            handle.submitted()
            handle.refused()
            handle.accepted()
        }
    }

    @Test
    fun shouldHandTheRecalledLoginToTheScreen() = runComposeUiTest {
        val manager = Recording().apply { recalled = StoredLogin("malcolm", "secret-pw") }
        var heard: StoredLogin? = null

        setContent {
            CompositionLocalProvider(LocalPasswordManager provides manager) { RecallSavedLogin { heard = it } }
        }
        waitForIdle()

        assertEquals(StoredLogin("malcolm", "secret-pw"), heard)
    }

    @Composable
    private fun CredentialFields(form: CredentialForm) {
        form.fields.forEach { field ->
            CredentialTextField(
                form = form,
                field = field,
                value = "",
                onValueChange = {},
                modifier = Modifier.testTag(field.name),
            )
        }
    }
}
