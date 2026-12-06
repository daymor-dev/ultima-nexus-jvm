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
 * The routes of the local account module, relative to the path it is mounted at.
 *
 * The same list the server serves; a test compares it with the server's own, so a route added on one side and not the
 * other fails the build instead of a sign-in screen.
 *
 * ```kotlin
 * val path = AccountRoutes.SIGN_IN
 * ```
 */
public object AccountRoutes {

    /** Opens a session with a username and a password. */
    public const val SIGN_IN: String = "/sign-in"

    /** Renews a session. */
    public const val REFRESH: String = "/refresh"

    /** Ends the session of one refresh token. */
    public const val SIGN_OUT: String = "/sign-out"

    /** Ends every session of the signed-in account. */
    public const val SIGN_OUT_ALL: String = "/sign-out-all"

    /** Proves the password again. */
    public const val REAUTHENTICATE: String = "/reauthenticate"

    /** Registers an account. */
    public const val REGISTER: String = "/register"

    /** Confirms an address with the mailed code. */
    public const val EMAIL_VERIFY: String = "/email/verify"

    /** Mails a new confirmation code. */
    public const val EMAIL_RESEND: String = "/email/resend"

    /** Mails a password reset code. */
    public const val PASSWORD_FORGOT: String = "/password/forgot"

    /** Sets a new password with the mailed code. */
    public const val PASSWORD_RESET: String = "/password/reset"

    /** Mails the code that confirms a change of password. */
    public const val PASSWORD_CHANGE_CODE: String = "/password/change/code"

    /** Changes the password. */
    public const val PASSWORD_CHANGE: String = "/password/change"

    /** Gives an account its first password. */
    public const val PASSWORD_SET: String = "/password/set"

    /** The profile and the deletion of the signed-in account. */
    public const val ACCOUNT: String = "/account"

    /** The providers linked to the signed-in account. */
    public const val PROVIDERS: String = "/account/providers"

    /** One provider linked to the signed-in account; `DELETE` removes it. */
    public const val PROVIDER: String = "/account/providers/{provider}"

    /** Changes the username. */
    public const val USERNAME_CHANGE: String = "/username/change"

    /** Starts a change of address. */
    public const val EMAIL_CHANGE: String = "/email/change"

    /** Completes a change of address. */
    public const val EMAIL_CHANGE_CONFIRM: String = "/email/change/confirm"

    /** Reverts a change of address its owner did not make. */
    public const val EMAIL_CHANGE_REPORT: String = "/email/change/report"

    /** Every route above, in one list. */
    public val all: List<String> =
        listOf(
            SIGN_IN,
            REFRESH,
            SIGN_OUT,
            SIGN_OUT_ALL,
            REAUTHENTICATE,
            REGISTER,
            EMAIL_VERIFY,
            EMAIL_RESEND,
            PASSWORD_FORGOT,
            PASSWORD_RESET,
            PASSWORD_CHANGE_CODE,
            PASSWORD_CHANGE,
            PASSWORD_SET,
            ACCOUNT,
            PROVIDERS,
            PROVIDER,
            USERNAME_CHANGE,
            EMAIL_CHANGE,
            EMAIL_CHANGE_CONFIRM,
            EMAIL_CHANGE_REPORT,
        )
}
