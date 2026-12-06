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

@file:OptIn(ExperimentalComposeUiApi::class)

package dev.daymor.ultimanexus.kmp.frontend

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.text.input.PlatformImeOptions
import dev.daymor.ultimanexus.kmp.account.CredentialField
import dev.daymor.ultimanexus.kmp.account.CredentialForm
import dev.daymor.ultimanexus.kmp.account.StoredLogin
import platform.UIKit.UITextContentTypeEmailAddress
import platform.UIKit.UITextContentTypeNewPassword
import platform.UIKit.UITextContentTypePassword
import platform.UIKit.UITextContentTypeUsername

/**
 * iOS's password AutoFill, reached through the text input options of the fields.
 *
 * Compose Multiplatform 1.13 shows iOS's own prompts to save a login and to fill a field when the username field has
 * the `username` text content type and the password field is secure text entry, with both on screen so that iOS
 * recognises a login form (Compose Multiplatform 1.13 release notes, checked 2026-11-17; Apple's "Enabling Password
 * AutoFill on a text input view" names `username`, `password` and `newPassword`). [imeOptions] gives
 * [CredentialTextField] exactly those, with `newPassword` on a password being chosen so that iOS offers a strong one.
 * The save prompt is iOS's: there is no mirror to keep and nothing to store from code, and a saved login is offered on
 * the field itself.
 *
 * Passkeys are the next step for this seam and are not part of it.
 */
public class IosPasswordManager : PasswordManager {

    override fun open(form: CredentialForm, onFilled: (CredentialField, String) -> Unit): CredentialMirror =
        PasswordManager.None.open(form, onFilled)

    override suspend fun remember(login: StoredLogin): Unit = Unit

    override suspend fun recall(): StoredLogin? = null

    override fun imeOptions(field: CredentialField): PlatformImeOptions = PlatformImeOptions {
        textContentType(
            when (field) {
                CredentialField.USERNAME -> UITextContentTypeUsername
                CredentialField.EMAIL -> UITextContentTypeEmailAddress
                CredentialField.CURRENT_PASSWORD -> UITextContentTypePassword
                CredentialField.NEW_PASSWORD -> UITextContentTypeNewPassword
            }
        )
        isSecureTextEntry(field.secret)
    }
}
