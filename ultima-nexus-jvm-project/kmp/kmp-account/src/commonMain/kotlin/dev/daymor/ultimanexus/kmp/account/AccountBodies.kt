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

import kotlinx.serialization.Serializable

// The JSON bodies of the account routes. Plain classes rather than data classes: a data class prints every property,
// and these hold passwords and codes that must never reach a log line.

@Serializable internal class ProvidersAnswer(val providers: List<ConnectedProvider> = emptyList())

@Serializable
internal class SignInBody(val username: String, val password: String) {

    override fun toString(): String = "SignInBody[username=$username]"
}

@Serializable
internal class RefreshBody(val refreshToken: String? = null) {

    override fun toString(): String = "RefreshBody[]"
}

@Serializable
internal class RegisterBody(val username: String, val email: String, val password: String) {

    override fun toString(): String = "RegisterBody[username=$username]"
}

@Serializable
internal class CodeBody(val code: String) {

    override fun toString(): String = "CodeBody[]"
}

@Serializable
internal class EmailBody(val email: String) {

    override fun toString(): String = "EmailBody[]"
}

@Serializable
internal class ResetBody(val code: String, val newPassword: String) {

    override fun toString(): String = "ResetBody[]"
}

@Serializable
internal class ChangePasswordBody(val currentPassword: String, val code: String, val newPassword: String) {

    override fun toString(): String = "ChangePasswordBody[]"
}

@Serializable
internal class NewPasswordBody(val newPassword: String) {

    override fun toString(): String = "NewPasswordBody[]"
}

@Serializable
internal class PasswordBody(val password: String) {

    override fun toString(): String = "PasswordBody[]"
}

@Serializable
internal class ChangeUsernameBody(val username: String, val currentPassword: String? = null) {

    override fun toString(): String = "ChangeUsernameBody[username=$username]"
}

@Serializable
internal class ChangeEmailBody(val email: String, val currentPassword: String? = null) {

    override fun toString(): String = "ChangeEmailBody[]"
}
