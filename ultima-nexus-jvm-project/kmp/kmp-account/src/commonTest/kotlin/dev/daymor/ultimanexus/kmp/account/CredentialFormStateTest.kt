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

package dev.daymor.ultimanexus.kmp.account

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * Tests the pure state behind the password manager integration: which fields each screen has, which tokens a browser is
 * told, and which login a finished form makes.
 */
class CredentialFormStateTest {

    @Test
    fun shouldSayCurrentPasswordOnSignInAndNewPasswordWhereOneIsChosen() {
        assertEquals(
            listOf("username", "current-password"),
            CredentialForm.SIGN_IN.fields.map { field -> field.autocomplete },
        )
        assertEquals(
            listOf("username", "email", "new-password"),
            CredentialForm.REGISTER.fields.map { field -> field.autocomplete },
        )
        assertEquals(listOf("new-password"), CredentialForm.RESET.fields.map { field -> field.autocomplete })
    }

    @Test
    fun shouldNeverOfferACurrentPasswordOnAFormThatChoosesOne() {
        val choosing = listOf(CredentialForm.REGISTER, CredentialForm.RESET, CredentialForm.FIRST_PASSWORD)

        choosing.forEach { form ->
            assertEquals(CredentialField.NEW_PASSWORD, form.savedPassword, form.name)
            assertFalse(CredentialField.CURRENT_PASSWORD in form.fields, form.name)
        }
    }

    @Test
    fun shouldSaveTheNewPasswordOfAChangeAndNotTheOldOne() {
        assertEquals(CredentialField.NEW_PASSWORD, CredentialForm.CHANGE_PASSWORD.savedPassword)
        assertEquals(CredentialField.CURRENT_PASSWORD, CredentialForm.SIGN_IN.savedPassword)
        assertEquals(CredentialField.CURRENT_PASSWORD, CredentialForm.STEP_UP.savedPassword)
    }

    @Test
    fun shouldMarkOnlyPasswordFieldsAsSecret() {
        assertEquals(
            setOf(CredentialField.CURRENT_PASSWORD, CredentialField.NEW_PASSWORD),
            CredentialField.entries.filter { field -> field.secret }.toSet(),
        )
        assertEquals(CredentialField.NEW_PASSWORD, CredentialField.passwordFor(choosing = true))
        assertEquals(CredentialField.CURRENT_PASSWORD, CredentialField.passwordFor(choosing = false))
    }

    @Test
    fun shouldGiveEveryFieldOfAFormADistinctInputName() {
        CredentialForm.entries.forEach { form ->
            val names = form.fields.map { field -> field.inputName }

            assertEquals(names.toSet().size, names.size, form.name)
        }
    }

    @Test
    fun shouldMakeALoginFromASignInForm() {
        val state =
            CredentialFormState(CredentialForm.SIGN_IN)
                .with(CredentialField.USERNAME, "  malcolm ")
                .with(CredentialField.CURRENT_PASSWORD, " pass word ")

        assertEquals(StoredLogin("malcolm", " pass word "), state.login())
    }

    @Test
    fun shouldMakeALoginOfTheNewPasswordOnRegistration() {
        val state =
            CredentialFormState(CredentialForm.REGISTER)
                .with(CredentialField.USERNAME, "malcolm")
                .with(CredentialField.EMAIL, "m@example.com")
                .with(CredentialField.NEW_PASSWORD, "chosen-secret")

        assertEquals(StoredLogin("malcolm", "chosen-secret"), state.login())
    }

    @Test
    fun shouldFileAResetUnderTheKnownUsernameOrNotAtAll() {
        val state = CredentialFormState(CredentialForm.RESET).with(CredentialField.NEW_PASSWORD, "chosen-secret")

        assertNull(state.login(), "a reset screen does not know whose password it is")
        assertEquals(StoredLogin("malcolm", "chosen-secret"), state.login(knownUsername = "malcolm"))
    }

    @Test
    fun shouldMakeNoLoginWithoutBothAUsernameAndAPassword() {
        val noPassword = CredentialFormState(CredentialForm.SIGN_IN).with(CredentialField.USERNAME, "malcolm")
        val noUsername = CredentialFormState(CredentialForm.SIGN_IN).with(CredentialField.CURRENT_PASSWORD, "secret")
        val blankUsername = noUsername.with(CredentialField.USERNAME, "   ")

        assertNull(noPassword.login())
        assertNull(noUsername.login())
        assertNull(blankUsername.login(knownUsername = " "))
    }

    @Test
    fun shouldIgnoreAFieldTheFormDoesNotHave() {
        val state = CredentialFormState(CredentialForm.SIGN_IN)

        assertSame(state, state.with(CredentialField.NEW_PASSWORD, "stray"))
        assertEquals("", state[CredentialField.NEW_PASSWORD])
    }

    @Test
    fun shouldLeaveTheEarlierStateAloneWhenAFieldChanges() {
        val before = CredentialFormState(CredentialForm.SIGN_IN)
        val after = before.with(CredentialField.USERNAME, "malcolm")

        assertEquals("", before[CredentialField.USERNAME])
        assertEquals("malcolm", after[CredentialField.USERNAME])
        assertSame(after, after.with(CredentialField.USERNAME, "malcolm"))
    }

    @Test
    fun shouldNeverPrintAPassword() {
        val state = CredentialFormState(CredentialForm.SIGN_IN).with(CredentialField.CURRENT_PASSWORD, "hunter2-secret")
        val login = StoredLogin("malcolm", "hunter2-secret")

        assertFalse("hunter2-secret" in state.toString())
        assertFalse("hunter2-secret" in login.toString())
        assertTrue("malcolm" in login.toString())
    }
}
