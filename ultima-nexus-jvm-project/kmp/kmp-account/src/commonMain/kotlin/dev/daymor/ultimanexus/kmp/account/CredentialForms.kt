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

/**
 * One field of a credentials form, as a password manager names it.
 *
 * The tokens are the HTML autofill field names (WHATWG HTML, "autofill detail tokens"), which web.dev's sign-in form
 * guidance (checked 2026-11-17) asks for on every sign-in, registration and password-change form: `username`,
 * `current-password` for a password that already exists and `new-password` for one being chosen. The two password
 * tokens are what tell a manager to fill a saved password on one form and to offer a generated one on the other; a
 * registration form that says `current-password` gets a stranger's saved password offered into it. Android and iOS read
 * the same distinction from their own content types, which the frontend maps from this enum.
 *
 * @property autocomplete the `autocomplete` attribute of the field's `<input>` in a browser.
 * @property inputType the `type` attribute of that input.
 * @property inputName the `name` attribute of that input.
 */
public enum class CredentialField(
    public val autocomplete: String,
    public val inputType: String,
    public val inputName: String,
) {
    /** The account's username; also the key a manager files the password under. */
    USERNAME("username", "text", "username"),

    /** An e-mail address. */
    EMAIL("email", "email", "email"),

    /** A password the account already has. */
    CURRENT_PASSWORD("current-password", "password", "password"),

    /** A password being chosen. */
    NEW_PASSWORD("new-password", "password", "new-password");

    /** Whether the field holds a secret, which a screen must mask. */
    public val secret: Boolean
        get() = inputType == PASSWORD_TYPE

    public companion object {

        /**
         * The purpose of a password field.
         *
         * @param choosing whether the field takes a password being chosen rather than one that exists.
         * @return [NEW_PASSWORD] when choosing, otherwise [CURRENT_PASSWORD].
         */
        public fun passwordFor(choosing: Boolean): CredentialField = if (choosing) NEW_PASSWORD else CURRENT_PASSWORD

        private const val PASSWORD_TYPE = "password"
    }
}

/**
 * The fields of one credentials form, which is what a browser's password manager recognises as a form to fill or to
 * offer to save.
 *
 * A form lists the fields a person sees and the username a password belongs to even where the screen does not ask for
 * it: a change-password form without the username leaves a manager to guess which saved entry to update.
 *
 * @property fields the form's fields in the order a manager reads them; the username first.
 */
public enum class CredentialForm(public val fields: List<CredentialField>) {
    /** The sign-in screen. */
    SIGN_IN(listOf(CredentialField.USERNAME, CredentialField.CURRENT_PASSWORD)),

    /** The registration screen: a new username, an address and a password to be saved with the username. */
    REGISTER(listOf(CredentialField.USERNAME, CredentialField.EMAIL, CredentialField.NEW_PASSWORD)),

    /** The reset screen: a new password for an account the screen does not name. */
    RESET(listOf(CredentialField.NEW_PASSWORD)),

    /** The account screen's change-password section: the current and the chosen password. */
    CHANGE_PASSWORD(listOf(CredentialField.USERNAME, CredentialField.CURRENT_PASSWORD, CredentialField.NEW_PASSWORD)),

    /** The account screen's first-password section of an account made by a provider sign-in. */
    FIRST_PASSWORD(listOf(CredentialField.USERNAME, CredentialField.NEW_PASSWORD)),

    /** The password dialog of a step-up: the password again for an action that needs a recent sign-in. */
    STEP_UP(listOf(CredentialField.USERNAME, CredentialField.CURRENT_PASSWORD));

    /** The password this form ends up saving: the one being chosen if the form has one, otherwise the one typed. */
    public val savedPassword: CredentialField
        get() =
            if (CredentialField.NEW_PASSWORD in fields) CredentialField.NEW_PASSWORD
            else CredentialField.CURRENT_PASSWORD

    /** Whether the person types the username on this screen. */
    public val asksForUsername: Boolean
        get() = this == SIGN_IN || this == REGISTER
}

/**
 * A username and password a password manager holds or is asked to hold.
 *
 * Never prints the password.
 *
 * @property username the account's username, as it is typed to sign in.
 * @property password the password; kept out of [toString].
 */
public class StoredLogin(public val username: String, public val password: String) {

    override fun toString(): String = "StoredLogin(username=$username, password=***)"

    override fun equals(other: Any?): Boolean =
        other is StoredLogin && other.username == username && other.password == password

    override fun hashCode(): Int = 31 * username.hashCode() + password.hashCode()
}

/**
 * Keeps a login the server has just accepted, in whatever store the platform has.
 *
 * [AccountSession] calls it after a sign-in, a registration, a reset or a password change succeeded and never before,
 * so a refused password is never offered for saving. The frontend's `PasswordManager` is the implementation that hands
 * the login to the platform's password manager.
 *
 * ```kotlin
 * val session = shellSession(engine = { Js.create() }, apiUrl = "/api", logins = BrowserPasswordManager())
 * ```
 */
public fun interface LoginKeeper {

    /**
     * Offers [login] to the platform's store.
     *
     * Returns without waiting for the person to answer a prompt. A failure is the keeper's to absorb: the session
     * ignores one, because a missing or refusing password manager must not fail a sign-in the server accepted.
     *
     * @param login the accepted login.
     */
    public suspend fun remember(login: StoredLogin)
}
