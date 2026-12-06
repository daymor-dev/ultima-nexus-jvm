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

import dev.daymor.ultimanexus.kmp.client.KmpClientException
import dev.daymor.ultimanexus.kmp.client.KmpClientRequest
import dev.daymor.ultimanexus.kmp.client.KmpClientTransport
import dev.daymor.ultimanexus.kmp.client.KmpFailure
import dev.daymor.ultimanexus.kmp.client.KmpFailureKind
import dev.daymor.ultimanexus.kmp.client.KmpHttpMethod
import dev.daymor.ultimanexus.kmp.client.encodedBody
import dev.daymor.ultimanexus.kmp.client.sendForObject

/**
 * Every route of the local account module, as suspending functions.
 *
 * A route client and nothing more: it holds no token and renews none. Build one on a transport that carries the
 * session's credentials for the routes of a signed-in caller, and one on a transport with none for the routes that
 * issue them. [AccountSession] does both and keeps the tokens; the routes that issue or invalidate a session are
 * `internal` so that no call can leave a stale token behind. A refused call raises a `KmpClientException`; read the
 * module's own refusal with [accountRefusal].
 *
 * The mail-sending routes answer the same way whether or not the address is known, so a screen cannot learn which
 * addresses are registered, and neither can this client.
 *
 * ```kotlin
 * val client = AccountClient(transport, service = "account", basePath = "/api/auth")
 * client.register("malcolm", "malcolm@example.com", password)
 * ```
 *
 * @param transport carries the requests.
 * @param service the logical service name the transport resolves to the server's base URL.
 * @param basePath where the module is mounted on that server.
 * @param acceptLanguage the language of the mails the server sends, an `Accept-Language` value, or `null` for the
 *   server's default.
 */
public class AccountClient(
    private val transport: KmpClientTransport,
    private val service: String = DEFAULT_SERVICE,
    basePath: String = DEFAULT_BASE_PATH,
    private val acceptLanguage: () -> String? = { null },
) {

    private val base: String = basePath.trimEnd('/')

    init {
        require(base.startsWith("/") && '{' !in base && '}' !in base) {
            "basePath must start with '/' and hold no '{' or '}': $basePath"
        }
    }

    /**
     * Registers an account. The server mails a confirmation code.
     *
     * @param username the username.
     * @param email the address.
     * @param password the password.
     */
    public suspend fun register(username: String, email: String, password: String) {
        post(AccountRoutes.REGISTER, encodedBody(RegisterBody(username, email, password)))
    }

    /**
     * Confirms an address with the mailed code.
     *
     * @param code the code as typed.
     */
    public suspend fun verifyEmail(code: String) {
        post(AccountRoutes.EMAIL_VERIFY, encodedBody(CodeBody(code)))
    }

    /**
     * Mails a new confirmation code.
     *
     * @param email the address.
     */
    public suspend fun resendVerification(email: String) {
        post(AccountRoutes.EMAIL_RESEND, encodedBody(EmailBody(email)))
    }

    /**
     * Mails a password reset code.
     *
     * @param email the address.
     */
    public suspend fun forgotPassword(email: String) {
        post(AccountRoutes.PASSWORD_FORGOT, encodedBody(EmailBody(email)))
    }

    /**
     * Sets a new password with the mailed code. It signs nobody in and ends every session of the account.
     *
     * @param code the mailed code.
     * @param newPassword the new password.
     */
    public suspend fun resetPassword(code: String, newPassword: String) {
        post(AccountRoutes.PASSWORD_RESET, encodedBody(ResetBody(code, newPassword)))
    }

    /** Mails the code that confirms a change of password. Needs a signed-in transport. */
    public suspend fun requestPasswordChangeCode() {
        post(AccountRoutes.PASSWORD_CHANGE_CODE, null)
    }

    /**
     * The signed-in account with the providers linked to it. Needs a signed-in transport.
     *
     * @return the profile.
     */
    public suspend fun profile(): AccountProfile =
        transport.sendForObject<AccountProfile>(request(KmpHttpMethod.GET, AccountRoutes.ACCOUNT, null))
            ?: throw emptyAnswer(AccountRoutes.ACCOUNT)

    /**
     * The identities the signed-in account signs in with, oldest first, each with the provider, its key, the date it
     * was linked and whether the provider can be removed now. Needs a signed-in transport.
     *
     * @return the identities, empty when none is linked.
     */
    public suspend fun providers(): List<ConnectedProvider> =
        (transport.sendForObject<ProvidersAnswer>(request(KmpHttpMethod.GET, AccountRoutes.PROVIDERS, null))
                ?: throw emptyAnswer(AccountRoutes.PROVIDERS))
            .providers

    /**
     * Removes a provider from the signed-in account. Needs a signed-in transport and a recent sign-in; a stale one is
     * refused with [AccountRefusal.STEP_UP_REQUIRED]. The server refuses with [AccountRefusal.LAST_SIGN_IN_METHOD] when
     * the provider is the account's only way to sign in and with [AccountRefusal.PROVIDER_NOT_LINKED] when the account
     * has no link there. [AccountSession.removeProvider] answers a stale sign-in itself.
     *
     * @param provider the provider's name as listed by [providers].
     */
    public suspend fun removeProvider(provider: String) {
        require(provider.isNotBlank()) { "provider must not be blank." }
        transport.send(
            request(
                KmpHttpMethod.DELETE,
                AccountRoutes.PROVIDER,
                null,
                mapOf("provider" to encodedPathSegment(provider)),
            )
        )
    }

    /**
     * Changes the username. Needs a signed-in transport and a recent sign-in or the current password.
     *
     * @param username the new username.
     * @param currentPassword the password in force, or `null` to rely on a recent sign-in.
     */
    public suspend fun changeUsername(username: String, currentPassword: String? = null) {
        post(AccountRoutes.USERNAME_CHANGE, encodedBody(ChangeUsernameBody(username, currentPassword)))
    }

    /**
     * Starts a change of address: a code goes to the new address. Needs a signed-in transport and a recent sign-in or
     * the current password.
     *
     * @param email the new address.
     * @param currentPassword the password in force, or `null` to rely on a recent sign-in.
     */
    public suspend fun requestEmailChange(email: String, currentPassword: String? = null) {
        post(AccountRoutes.EMAIL_CHANGE, encodedBody(ChangeEmailBody(email, currentPassword)))
    }

    /**
     * Completes a change of address with the code sent to the new address. Needs a signed-in transport.
     *
     * @param code the code as typed.
     */
    public suspend fun confirmEmailChange(code: String) {
        post(AccountRoutes.EMAIL_CHANGE_CONFIRM, encodedBody(CodeBody(code)))
    }

    /**
     * Reverts a change of address its owner did not make, and ends every session. The code comes from the notice sent
     * to the old address.
     *
     * @param code the code as typed.
     */
    public suspend fun reportEmailChange(code: String) {
        post(AccountRoutes.EMAIL_CHANGE_REPORT, encodedBody(CodeBody(code)))
    }

    internal suspend fun signIn(username: String, password: String): AccountTokens =
        tokens(AccountRoutes.SIGN_IN, encodedBody(SignInBody(username, password)))

    // A browser has no refresh token to send: its cookie travels with the call, so an empty object is the body.
    internal suspend fun refresh(refreshToken: String?): AccountTokens =
        tokens(AccountRoutes.REFRESH, encodedBody(RefreshBody(refreshToken)))

    internal suspend fun signOut(refreshToken: String?) {
        post(AccountRoutes.SIGN_OUT, encodedBody(RefreshBody(refreshToken)))
    }

    internal suspend fun signOutEverywhere() {
        post(AccountRoutes.SIGN_OUT_ALL, null)
    }

    internal suspend fun reauthenticate(password: String): AccountTokens =
        tokens(AccountRoutes.REAUTHENTICATE, encodedBody(PasswordBody(password)))

    internal suspend fun changePassword(currentPassword: String, code: String, newPassword: String): AccountTokens =
        tokens(AccountRoutes.PASSWORD_CHANGE, encodedBody(ChangePasswordBody(currentPassword, code, newPassword)))

    internal suspend fun setFirstPassword(newPassword: String): AccountTokens =
        tokens(AccountRoutes.PASSWORD_SET, encodedBody(NewPasswordBody(newPassword)))

    internal suspend fun deleteAccount() {
        transport.send(request(KmpHttpMethod.DELETE, AccountRoutes.ACCOUNT, null))
    }

    private suspend fun tokens(route: String, body: String): AccountTokens =
        transport.sendForObject<AccountTokens>(request(KmpHttpMethod.POST, route, body)) ?: throw emptyAnswer(route)

    private suspend fun post(route: String, body: String?) {
        transport.send(request(KmpHttpMethod.POST, route, body))
    }

    private fun request(
        method: KmpHttpMethod,
        route: String,
        body: String?,
        pathVariables: Map<String, String> = emptyMap(),
    ): KmpClientRequest {
        val language = acceptLanguage()

        return KmpClientRequest(
            method = method,
            service = service,
            pathTemplate = base + route,
            pathVariables = pathVariables,
            headers = if (language == null) emptyMap() else mapOf(ACCEPT_LANGUAGE to language),
            body = body,
        )
    }

    // Everything but the unreserved characters of RFC 3986 is percent-encoded, so a name can never add a path segment.
    private fun encodedPathSegment(value: String): String =
        value.encodeToByteArray().joinToString("") { byte ->
            val code = byte.toInt() and BYTE_MASK
            val char = code.toChar()

            if (char in 'a'..'z' || char in 'A'..'Z' || char in '0'..'9' || char in "-._~") {
                char.toString()
            } else {
                "%" + code.toString(HEX_RADIX).uppercase().padStart(2, '0')
            }
        }

    private fun emptyAnswer(route: String): KmpClientException =
        KmpClientException(
            "The account server answered $route with no body.",
            KmpFailure(KmpFailureKind.SERVER_ERROR, "Empty answer from $route."),
        )

    /** Holds the defaults. */
    public companion object {

        /** The logical service name the routes are sent to unless another is given. */
        public const val DEFAULT_SERVICE: String = "account"

        /** Where the server mounts the module unless configured otherwise. */
        public const val DEFAULT_BASE_PATH: String = "/auth"

        private const val ACCEPT_LANGUAGE = "Accept-Language"

        private const val BYTE_MASK = 0xFF

        private const val HEX_RADIX = 16
    }
}
