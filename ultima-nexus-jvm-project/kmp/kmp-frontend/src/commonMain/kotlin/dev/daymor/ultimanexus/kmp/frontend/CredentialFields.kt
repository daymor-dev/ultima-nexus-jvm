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

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextFieldLabelScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.platform.LocalAutofillManager
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PlatformImeOptions
import dev.daymor.ultimanexus.kmp.account.CredentialField
import dev.daymor.ultimanexus.kmp.account.CredentialForm
import dev.daymor.ultimanexus.kmp.account.CredentialFormState
import dev.daymor.ultimanexus.kmp.account.StoredLogin

/**
 * The Compose content type that stands for [field] on [form], which Android's Autofill framework and its credential
 * providers read from the semantics tree (developer.android.com, "Autofill in Compose", checked 2026-11-17).
 *
 * A username being chosen is [ContentType.NewUsername] and a password being chosen [ContentType.NewPassword], which is
 * what lets a provider offer a generated password on registration and a saved one on sign-in.
 *
 * @param form the form the field is on.
 * @param field which field.
 * @return the content type.
 */
public fun credentialContentType(form: CredentialForm, field: CredentialField): ContentType =
    when (field) {
        CredentialField.USERNAME ->
            if (form == CredentialForm.REGISTER) ContentType.NewUsername else ContentType.Username
        CredentialField.EMAIL -> ContentType.EmailAddress
        CredentialField.CURRENT_PASSWORD -> ContentType.Password
        CredentialField.NEW_PASSWORD -> ContentType.NewPassword
    }

/**
 * The keyboard a credential field asks for: a password keyboard for a secret, an address keyboard for an e-mail, and
 * for a username one that does not capitalise or correct what is typed.
 *
 * @param field which field.
 * @param imeAction the action key.
 * @param platform the platform's text input options for the field, from [PasswordManager.imeOptions].
 * @return the options.
 */
public fun credentialKeyboardOptions(
    field: CredentialField,
    imeAction: ImeAction,
    platform: PlatformImeOptions? = null,
): KeyboardOptions =
    KeyboardOptions(
        capitalization = KeyboardCapitalization.None,
        autoCorrectEnabled = false,
        keyboardType =
            when (field) {
                CredentialField.EMAIL -> KeyboardType.Email
                CredentialField.CURRENT_PASSWORD,
                CredentialField.NEW_PASSWORD -> KeyboardType.Password
                CredentialField.USERNAME -> KeyboardType.Text
            },
        imeAction = imeAction,
        platformImeOptions = platform,
    )

/**
 * Whether a credential field shows its text: only a secret that is not [revealed] is hidden.
 *
 * @param field which field.
 * @param revealed whether the person asked to see the secret.
 * @return the obfuscation mode of the field.
 */
internal fun credentialObfuscation(field: CredentialField, revealed: Boolean): TextObfuscationMode =
    if (field.secret && !revealed) TextObfuscationMode.Hidden else TextObfuscationMode.Visible

/**
 * A text field for one credential: it carries the content type, the keyboard and the masking the platform's password
 * manager needs, so an application's sign-in, registration and reset screens do not hand-roll them.
 *
 * A secret is drawn by Material 3's `OutlinedSecureTextField`, which Compose recommends for passwords (the
 * `VisualTransformation` text fields are deprecated, checked 2026-11-17), and a username or an address by the
 * state-based `OutlinedTextField`. Use it with [rememberCredentialForm], which makes the form visible to a browser's
 * password manager. A secret is masked unless [revealed]; the reveal button is the application's own [trailingIcon],
 * because its words belong to the application's translations.
 *
 * ```kotlin
 * CredentialTextField(CredentialForm.SIGN_IN, CredentialField.USERNAME, state[CredentialField.USERNAME], {
 *     state = state.with(CredentialField.USERNAME, it)
 * }, label = { Text("Username") })
 * ```
 *
 * @param form the form the field is on.
 * @param field which field.
 * @param value what has been typed.
 * @param onValueChange invoked as it is edited.
 * @param modifier applied to the field.
 * @param label the field's label.
 * @param revealed whether a secret is shown in clear.
 * @param trailingIcon the reveal control or any other trailing content.
 * @param supportingText what is said under the field.
 * @param isError whether the field is drawn as refused.
 * @param imeAction the keyboard's action key: [ImeAction.Next] unless this is the form's last field.
 * @param onSubmit invoked when the action key is [ImeAction.Done] or [ImeAction.Go] and pressed.
 */
@Composable
public fun CredentialTextField(
    form: CredentialForm,
    field: CredentialField,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: @Composable (() -> Unit)? = null,
    revealed: Boolean = false,
    trailingIcon: @Composable (() -> Unit)? = null,
    supportingText: @Composable (() -> Unit)? = null,
    isError: Boolean = false,
    imeAction: ImeAction = ImeAction.Next,
    onSubmit: () -> Unit = {},
) {
    val manager = LocalPasswordManager.current
    val text = rememberTextFieldState(value)
    val latestValue by rememberUpdatedState(value)
    val latestChange by rememberUpdatedState(onValueChange)
    val submitting = imeAction == ImeAction.Done || imeAction == ImeAction.Go
    val latestSubmit by rememberUpdatedState(onSubmit)
    val semantic = modifier.semantics { contentType = credentialContentType(form, field) }
    val options = credentialKeyboardOptions(field, imeAction, manager.imeOptions(field))
    val onAction = KeyboardActionHandler { performDefaultAction ->
        if (submitting) latestSubmit() else performDefaultAction()
    }
    val labelContent: @Composable (TextFieldLabelScope.() -> Unit)? = label?.let { content -> { content() } }

    LaunchedEffect(value) {
        if (text.text.toString() != value) {
            text.setTextAndPlaceCursorAtEnd(value)
        }
    }
    LaunchedEffect(text) {
        snapshotFlow { text.text.toString() }.collect { typed -> if (typed != latestValue) latestChange(typed) }
    }

    if (field.secret) {
        OutlinedSecureTextField(
            state = text,
            modifier = semantic,
            label = labelContent,
            trailingIcon = trailingIcon,
            supportingText = supportingText,
            isError = isError,
            textObfuscationMode = credentialObfuscation(field, revealed),
            keyboardOptions = options,
            onKeyboardAction = onAction,
        )
    } else {
        OutlinedTextField(
            state = text,
            modifier = semantic,
            label = labelContent,
            trailingIcon = trailingIcon,
            supportingText = supportingText,
            isError = isError,
            lineLimits = TextFieldLineLimits.SingleLine,
            keyboardOptions = options,
            onKeyboardAction = onAction,
        )
    }
}

/**
 * What a screen tells the password manager about the form it shows.
 *
 * The three calls are the three moments a manager cares about: the person submitting, the server accepting and the
 * server refusing. A browser decides to offer saving from a real `submit` followed by the form going away; Android and
 * iOS from the autofill context being committed. A refused password must never be offered for saving, which is why
 * [accepted] and [refused] are separate calls.
 */
public class CredentialFormHandle
internal constructor(
    private val mirror: CredentialMirror,
    private val commitAutofill: () -> Unit,
    private val cancelAutofill: () -> Unit,
) {

    /** The person pressed the form's button: the browser sees a `submit` of the mirror form. */
    public fun submitted() {
        mirror.submit()
    }

    /**
     * The server accepted the login: Android and iOS offer to save it. In a browser the form leaves with the screen,
     * which is the signal that sign-in succeeded (web.dev, "Sign-in form best practices", checked 2026-11-17), so the
     * application must leave the screen after this call.
     */
    public fun accepted() {
        commitAutofill()
    }

    /** The server refused the login: nothing is offered for saving. */
    public fun refused() {
        cancelAutofill()
    }
}

/**
 * Shows the platform's password manager the form a screen draws, for as long as the screen is composed.
 *
 * The mirror is kept equal to [state], so what the person types into the canvas is what a browser would save, and a
 * value the browser's autofill writes comes back through [onFilled]. For a form that does not ask for the username
 * (reset, change password) pass [knownUsername], so the manager files the password under the account.
 *
 * ```kotlin
 * val form = rememberCredentialForm(state) { field, value -> state = state.with(field, value) }
 * Button(onClick = { form.submitted(); scope.launch { signIn(state) } }) { Text("Sign in") }
 * ```
 *
 * @param state what the form holds now.
 * @param knownUsername the account's username when the screen does not ask for it.
 * @param onFilled receives a value the password manager put into one of the form's fields.
 * @return the handle to tell the manager what happened.
 */
@Composable
public fun rememberCredentialForm(
    state: CredentialFormState,
    knownUsername: String? = null,
    onFilled: (CredentialField, String) -> Unit,
): CredentialFormHandle {
    val manager = LocalPasswordManager.current
    val autofill = LocalAutofillManager.current
    val latest by rememberUpdatedState(onFilled)
    val mirror = remember(manager, state.form) { DeferredMirror() }

    // The form is attached by the effect, never while composing: a composition that is abandoned leaves nothing in the
    // page, and the effects of the screens that left are disposed before those of the screens that arrived start.
    DisposableEffect(mirror) {
        mirror.attach(manager.open(state.form) { field, value -> latest(field, value) })
        onDispose { mirror.close() }
    }
    SideEffect {
        state.form.fields.forEach { field ->
            val shown =
                if (field == CredentialField.USERNAME) state[field].ifEmpty { knownUsername.orEmpty() }
                else state[field]

            mirror.update(field, shown)
        }
    }

    return remember(mirror, autofill) { CredentialFormHandle(mirror, { autofill?.commit() }, { autofill?.cancel() }) }
}

/**
 * Asks the platform's store for a saved login once when the sign-in screen appears, and hands it to [onRecalled].
 *
 * Nothing happens where the platform has no store to ask ([PasswordManager.None]) or the person has nothing saved or
 * dismisses the chooser.
 *
 * @param onRecalled receives the login the person chose; fill the sign-in form's fields with it.
 */
@Composable
public fun RecallSavedLogin(onRecalled: (StoredLogin) -> Unit) {
    val manager = LocalPasswordManager.current
    val latest by rememberUpdatedState(onRecalled)

    LaunchedEffect(manager) { manager.recall()?.let { login -> latest(login) } }
}
