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
 * What the fields of one credentials form hold, and which login that makes.
 *
 * Immutable: every edit answers a new state, so a screen keeps it in a `mutableStateOf` and a test reads it without a
 * UI. A field the form does not have is ignored, so a screen cannot leak a value into a form that has no place for it.
 * It never prints a value.
 *
 * ```kotlin
 * var state = CredentialFormState(CredentialForm.REGISTER)
 * state = state.with(CredentialField.USERNAME, "malcolm").with(CredentialField.NEW_PASSWORD, secret)
 * state.login()   // StoredLogin("malcolm", secret), once the server accepted the registration
 * ```
 *
 * @property form which form the values belong to.
 */
public class CredentialFormState
private constructor(public val form: CredentialForm, private val values: Map<CredentialField, String>) {

    /**
     * An empty state of [form].
     *
     * @param form which form.
     */
    public constructor(form: CredentialForm) : this(form, emptyMap())

    /**
     * What [field] holds.
     *
     * @param field which field.
     * @return its text, empty when nothing was typed or the form has no such field.
     */
    public operator fun get(field: CredentialField): String = values[field].orEmpty()

    /**
     * The state after [field] changed.
     *
     * @param field which field.
     * @param value its new text.
     * @return the new state; this one when the form has no such field or the text is the same.
     */
    public fun with(field: CredentialField, value: String): CredentialFormState =
        if (field !in form.fields || this[field] == value) {
            this
        } else {
            CredentialFormState(form, values + (field to value))
        }

    /**
     * The login this form holds, to hand to a password manager once the server accepted it.
     *
     * The username is the form's own when the person typed one, and [knownUsername] otherwise, which is how a reset or
     * a change-password screen files the new password under the account it belongs to. The password is the form's
     * [CredentialForm.savedPassword]. Surrounding blanks of the username are dropped, the password is kept exactly.
     *
     * @param knownUsername the account's username when the screen does not ask for it, for example from the claims.
     * @return the login, or `null` when a username or a password is missing: nothing is worth saving without both.
     */
    public fun login(knownUsername: String? = null): StoredLogin? {
        val username = this[CredentialField.USERNAME].trim().ifEmpty { knownUsername?.trim().orEmpty() }
        val password = this[form.savedPassword]

        return if (username.isEmpty() || password.isEmpty()) null else StoredLogin(username, password)
    }

    override fun toString(): String = "CredentialFormState(form=$form, fields=${values.keys.sorted()})"

    override fun equals(other: Any?): Boolean =
        other is CredentialFormState && other.form == form && other.values == values

    override fun hashCode(): Int = 31 * form.hashCode() + values.hashCode()
}
