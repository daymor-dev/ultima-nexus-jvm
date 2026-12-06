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

package dev.daymor.ultimanexus.jvm.example.spring.frontend.multiplatform

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import dev.daymor.ultimanexus.kmp.account.AccountSession
import dev.daymor.ultimanexus.kmp.account.CredentialField
import dev.daymor.ultimanexus.kmp.account.CredentialForm
import dev.daymor.ultimanexus.kmp.account.CredentialFormState
import dev.daymor.ultimanexus.kmp.client.KmpClientException
import dev.daymor.ultimanexus.kmp.frontend.CredentialTextField
import dev.daymor.ultimanexus.kmp.frontend.RecallSavedLogin
import dev.daymor.ultimanexus.kmp.frontend.rememberCredentialForm
import kotlinx.coroutines.launch

/**
 * The sign-in screen of an application whose session was built with a password manager.
 *
 * It shows what an application writes to get password saving and filling on every platform: the two
 * [CredentialTextField]s, [rememberCredentialForm] to tell the platform about the form, and [RecallSavedLogin] to fill
 * the fields with a saved login. Saving itself is not here: the session was built with `logins = <the platform's
 * PasswordManager>` (`BrowserPasswordManager` in `WebApp`, `IosPasswordManager` in `IosApp`, the default elsewhere), so
 * the login is offered to the manager once the server accepted it and never before.
 *
 * Put it in the `signedOut` slot of the shell's `SessionGate`.
 *
 * @param session the application's account session.
 */
@Composable
public fun SignInScreen(session: AccountSession) {
    var state by remember { mutableStateOf(CredentialFormState(CredentialForm.SIGN_IN)) }
    var refused by remember { mutableStateOf(false) }
    var revealed by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val form = rememberCredentialForm(state) { field, value -> state = state.with(field, value) }

    RecallSavedLogin { login ->
        state =
            state.with(CredentialField.USERNAME, login.username).with(CredentialField.CURRENT_PASSWORD, login.password)
    }

    val signIn: () -> Unit = {
        form.submitted()
        scope.launch {
            try {
                session.signIn(state[CredentialField.USERNAME], state[CredentialField.CURRENT_PASSWORD])
                form.accepted()
            } catch (failure: KmpClientException) {
                refused = true
                form.refused()
            }
        }
    }

    Column(modifier = Modifier.fillMaxWidth().padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        CredentialTextField(
            form = CredentialForm.SIGN_IN,
            field = CredentialField.USERNAME,
            value = state[CredentialField.USERNAME],
            onValueChange = { state = state.with(CredentialField.USERNAME, it) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Username") },
            isError = refused,
        )
        CredentialTextField(
            form = CredentialForm.SIGN_IN,
            field = CredentialField.CURRENT_PASSWORD,
            value = state[CredentialField.CURRENT_PASSWORD],
            onValueChange = { state = state.with(CredentialField.CURRENT_PASSWORD, it) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Password") },
            revealed = revealed,
            trailingIcon = {
                TextButton(onClick = { revealed = !revealed }) { Text(if (revealed) "Hide" else "Show") }
            },
            isError = refused,
            supportingText = { if (refused) Text("Sign-in refused", color = MaterialTheme.colorScheme.error) },
            imeAction = ImeAction.Done,
            onSubmit = signIn,
        )
        Button(onClick = signIn, modifier = Modifier.fillMaxWidth()) { Text("Sign in") }
    }
}
