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
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * The refusals the account server reports, as a closed set a screen can branch on.
 *
 * The server reports a refusal as an RFC 9457 problem whose title is one of these codes. A sign-in refusal is the same
 * whether the username is unknown, the password wrong, the account locked or unconfirmed, and a code refusal is the
 * same whether the code was unknown, spent, expired or meant for another purpose; the client cannot tell them apart and
 * neither can anyone watching it.
 *
 * ```kotlin
 * when (failure.accountRefusal()) {
 *     AccountRefusal.STEP_UP_REQUIRED -> askForThePassword()
 *     else -> show(failure.failure.userMessage())
 * }
 * ```
 *
 * @property code the problem title the server sends.
 */
public enum class AccountRefusal(public val code: String) {

    /** The username or the password is not correct. */
    SIGN_IN_REFUSED("sign_in_refused"),

    /** The refresh token is not valid: spent, expired or revoked. */
    REFRESH_REFUSED("refresh_refused"),

    /** The action needs a more recent sign-in; prove the password again. */
    STEP_UP_REQUIRED("insufficient_user_authentication"),

    /** The code is not valid. */
    CODE_REFUSED("one_time_token_refused"),

    /** A submitted value broke a rule; [accountReasons] names the rules. */
    INVALID_REQUEST("invalid_account_request"),

    /** Registration is closed. */
    REGISTRATION_CLOSED("registration_closed"),

    /** The username or the address is taken. */
    CONFLICT("account_conflict"),

    /** The account has no link to that provider. */
    PROVIDER_NOT_LINKED("provider_not_linked"),

    /** The provider is the only way left to sign in; set a password or link another provider first. */
    LAST_SIGN_IN_METHOD("last_sign_in_method"),

    /**
     * The call needs a confirmed address and the account has none (an emailless account, see
     * [AccountProfile.emailless]); add one with [AccountClient.requestEmailChange] first.
     */
    EMAIL_REQUIRED("email_required"),

    /** A browser call another origin caused. */
    CROSS_SITE("cross_site_refused"),
}

/**
 * The account refusal this failure carries.
 *
 * @return the refusal, or `null` when the failure is not one the account server reported.
 */
public fun KmpClientException.accountRefusal(): AccountRefusal? {
    val title = problem?.title ?: return null

    return AccountRefusal.entries.firstOrNull { refusal -> refusal.code == title }
}

/**
 * The rules a refused request broke, in words the server marks fit to show.
 *
 * @return the reasons, empty when the failure names none.
 */
public fun KmpClientException.accountReasons(): List<String> =
    ((problem?.extensions?.get("reasons")) as? JsonArray)
        ?.mapNotNull { element -> (element as? JsonPrimitive)?.contentOrNull }
        .orEmpty()
