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

import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import dev.daymor.ultimanexus.kmp.account.CredentialField
import dev.daymor.ultimanexus.kmp.account.CredentialForm
import dev.daymor.ultimanexus.kmp.account.StoredLogin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.test.runTest

/**
 * Tests what a screen tells the platform about a credential field, and the manager that does nothing.
 *
 * The content type is what Android's autofill reads, so a registration form that said `Password` where it means
 * `NewPassword` would be offered a stranger's saved password: each pairing is pinned here.
 */
class PasswordManagerTest {

    @Test
    fun shouldTellAutofillWhichPasswordIsBeingChosen() {
        assertEquals(
            ContentType.Password,
            credentialContentType(CredentialForm.SIGN_IN, CredentialField.CURRENT_PASSWORD),
        )
        assertEquals(
            ContentType.NewPassword,
            credentialContentType(CredentialForm.REGISTER, CredentialField.NEW_PASSWORD),
        )
        assertEquals(ContentType.NewPassword, credentialContentType(CredentialForm.RESET, CredentialField.NEW_PASSWORD))
    }

    @Test
    fun shouldCallAUsernameNewOnlyOnRegistration() {
        assertEquals(ContentType.NewUsername, credentialContentType(CredentialForm.REGISTER, CredentialField.USERNAME))
        assertEquals(ContentType.Username, credentialContentType(CredentialForm.SIGN_IN, CredentialField.USERNAME))
        assertEquals(
            ContentType.Username,
            credentialContentType(CredentialForm.CHANGE_PASSWORD, CredentialField.USERNAME),
        )
        assertEquals(ContentType.EmailAddress, credentialContentType(CredentialForm.REGISTER, CredentialField.EMAIL))
    }

    @Test
    fun shouldAskForAPasswordKeyboardOnlyForSecrets() {
        val keyboards =
            CredentialField.entries.associateWith { field ->
                credentialKeyboardOptions(field, ImeAction.Next).keyboardType
            }

        assertEquals(KeyboardType.Password, keyboards[CredentialField.CURRENT_PASSWORD])
        assertEquals(KeyboardType.Password, keyboards[CredentialField.NEW_PASSWORD])
        assertEquals(KeyboardType.Email, keyboards[CredentialField.EMAIL])
        assertEquals(KeyboardType.Text, keyboards[CredentialField.USERNAME])
    }

    @Test
    fun shouldPassTheActionKeyAndThePlatformOptionsOn() {
        val options = credentialKeyboardOptions(CredentialField.USERNAME, ImeAction.Done)

        assertEquals(ImeAction.Done, options.imeAction)
        assertNull(options.platformImeOptions)
    }

    @Test
    fun shouldOfferNothingFromTheManagerThatDoesNothing() = runTest {
        val manager = PasswordManager.None
        val mirror =
            manager.open(CredentialForm.SIGN_IN) { _, _ -> error("nothing is filled by a manager that does nothing") }

        mirror.update(CredentialField.USERNAME, "malcolm")
        mirror.submit()
        mirror.close()
        manager.remember(StoredLogin("malcolm", "secret-pw"))

        assertNull(manager.recall())
        assertNull(manager.imeOptions(CredentialField.USERNAME))
    }

    @Test
    fun shouldHideOnlyASecretThatIsNotRevealed() {
        assertEquals(
            TextObfuscationMode.Hidden,
            credentialObfuscation(CredentialField.CURRENT_PASSWORD, revealed = false),
        )
        assertEquals(TextObfuscationMode.Hidden, credentialObfuscation(CredentialField.NEW_PASSWORD, revealed = false))
        assertEquals(TextObfuscationMode.Visible, credentialObfuscation(CredentialField.NEW_PASSWORD, revealed = true))
        assertEquals(TextObfuscationMode.Visible, credentialObfuscation(CredentialField.USERNAME, revealed = false))
        assertEquals(TextObfuscationMode.Visible, credentialObfuscation(CredentialField.EMAIL, revealed = false))
    }
}
