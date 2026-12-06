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

import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.input.PlatformImeOptions
import dev.daymor.ultimanexus.kmp.account.CredentialField
import dev.daymor.ultimanexus.kmp.account.CredentialForm
import dev.daymor.ultimanexus.kmp.account.LoginKeeper
import dev.daymor.ultimanexus.kmp.account.StoredLogin

/**
 * What a platform offers a password manager, behind one seam.
 *
 * A password manager sees a screen's fields only where the platform lets it: Android and iOS read what a field is from
 * the semantics tree and the text input options ([CredentialTextField] sets both), so there the seam has little to do
 * and the platform's own prompt saves what was typed. A browser sees nothing of a Compose screen, which is drawn on a
 * canvas, so [open] puts a real `<form>` beside it and [remember] and [recall] use the Credential Management API where
 * the browser has it. A desktop has no password manager an application can reach, and uses [None].
 *
 * An interface rather than an `expect` declaration, for the reason [FilePicker] gives: the target set is the
 * consumer's. The framework ships `BrowserPasswordManager` (wasmJs) and `IosPasswordManager` (iOS); Android and desktop
 * use [None]. Passkeys (WebAuthn) are the next credential this seam is meant to carry, as a sibling of [recall] and
 * [remember]; they are not part of it today.
 *
 * ```kotlin
 * CompositionLocalProvider(LocalPasswordManager provides BrowserPasswordManager()) { App() }
 * ```
 */
public interface PasswordManager : LoginKeeper {

    /**
     * Opens a mirror of a credentials form the platform's password manager can read.
     *
     * @param form which form is on screen.
     * @param onFilled invoked when the password manager or the browser's autofill puts a value into one of the form's
     *   fields.
     * @return the mirror, to be closed when the screen goes.
     */
    public fun open(form: CredentialForm, onFilled: (CredentialField, String) -> Unit): CredentialMirror

    /**
     * Asks the platform's store for a saved login, to fill the sign-in screen with.
     *
     * Bounded: a platform whose prompt the person leaves open answers `null` after its own limit.
     *
     * @return the login the person chose, or `null` when there is none or the platform has no store to ask.
     */
    public suspend fun recall(): StoredLogin?

    /**
     * The platform text input options that mark [field] for the platform's autofill, or `null` when the semantics carry
     * it.
     *
     * @param field which field.
     * @return the options to put into the field's keyboard options, or `null`.
     */
    public fun imeOptions(field: CredentialField): PlatformImeOptions? = null

    /** The managers the framework does not ship a platform implementation for. */
    public companion object {

        /**
         * A manager that does nothing: the platform's own autofill, reached through the field semantics, is all there
         * is. Android, desktop and tests.
         */
        public val None: PasswordManager =
            object : PasswordManager {
                override fun open(form: CredentialForm, onFilled: (CredentialField, String) -> Unit): CredentialMirror =
                    NoMirror

                override suspend fun remember(login: StoredLogin) = Unit

                override suspend fun recall(): StoredLogin? = null
            }
    }
}

/**
 * A form a platform's password manager can see, kept in step with the fields drawn on screen.
 *
 * It exists where the screen's own text fields are invisible to the manager: a browser only offers to save or fill what
 * it finds as `<input>` elements in a `<form>`.
 */
public interface CredentialMirror {

    /**
     * Shows the manager what the screen's field now holds.
     *
     * @param field which field.
     * @param value its text; a field the form does not have is ignored.
     */
    public fun update(field: CredentialField, value: String)

    /** The person submitted the form; the manager may remember the values it holds once the form goes. */
    public fun submit()

    /** The form's screen has gone. */
    public fun close()
}

private object NoMirror : CredentialMirror {
    override fun update(field: CredentialField, value: String) = Unit

    override fun submit() = Unit

    override fun close() = Unit
}

/**
 * The password manager the credential fields of this composition use.
 *
 * Provide one at the root, next to the theme. The default is [PasswordManager.None].
 */
public val LocalPasswordManager: ProvidableCompositionLocal<PasswordManager> = staticCompositionLocalOf {
    PasswordManager.None
}
