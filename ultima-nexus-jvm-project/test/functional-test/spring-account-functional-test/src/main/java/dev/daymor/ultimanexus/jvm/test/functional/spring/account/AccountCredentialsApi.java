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

package dev.daymor.ultimanexus.jvm.test.functional.spring.account;

import org.springframework.http.HttpMethod;

import dev.daymor.ultimanexus.jvm.adapter.input.web.account.AccountRoutes;

/**
 * The routes that recover and change the credentials and the identity of an account, and delete it.
 *
 * {@snippet :
 *
 * AccountAnswer accepted = AccountApi.nativeClient(port).credentials().forgotPassword("m@example.org");
 * }
 *
 * @author Malcolm Rozé
 * @see    AccountApi
 * @since  0.9.0
 */
public final class AccountCredentialsApi {

    /** The JSON field username. */
    private static final String USERNAME = "username";

    /** The JSON field email. */
    private static final String EMAIL = "email";

    /** The JSON field code. */
    private static final String CODE = "code";

    /** The JSON field currentPassword. */
    private static final String CURRENT_PASSWORD = "currentPassword";

    /** The JSON field newPassword. */
    private static final String NEW_PASSWORD = "newPassword";

    /** The transport. */
    private final AccountApi api;

    AccountCredentialsApi(final AccountApi api) {

        this.api = api;
    }

    /**
     * Mails a reset code.
     *
     * @param  email the address.
     * @return       the answer.
     */
    public AccountAnswer forgotPassword(final String email) {

        return api.send(HttpMethod.POST, AccountRoutes.PASSWORD_FORGOT, null, JsonBodies.pair(EMAIL, email));
    }

    /**
     * Sets a new password with the mailed code.
     *
     * @param  code        the code.
     * @param  newPassword the new password.
     * @return             the answer.
     */
    public AccountAnswer resetPassword(final String code, final String newPassword) {

        return api.send(HttpMethod.POST, AccountRoutes.PASSWORD_RESET, null,
            JsonBodies.pair(CODE, code) + "," + JsonBodies.pair(NEW_PASSWORD, newPassword));
    }

    /**
     * Mails the code that confirms a change of password.
     *
     * @param  accessToken the access token.
     * @return             the answer.
     */
    public AccountAnswer requestPasswordChangeCode(final String accessToken) {

        return api.send(HttpMethod.POST, AccountRoutes.PASSWORD_CHANGE_CODE, accessToken, null);
    }

    /**
     * Changes the password.
     *
     * @param  accessToken the access token.
     * @param  change      the current password, the mailed code and the new password.
     * @return             the answer.
     */
    public AccountAnswer changePassword(final String accessToken, final PasswordChange change) {

        return api.send(HttpMethod.POST, AccountRoutes.PASSWORD_CHANGE, accessToken,
            JsonBodies.pair(CURRENT_PASSWORD, change.current())
                + ","
                + JsonBodies.pair(CODE, change.code())
                + ","
                + JsonBodies.pair(NEW_PASSWORD, change.replacement()));
    }

    /**
     * Deletes the account.
     *
     * @param  accessToken the access token, whose sign-in must be recent.
     * @return             the answer.
     */
    public AccountAnswer deleteAccount(final String accessToken) {

        return api.send(HttpMethod.DELETE, AccountRoutes.ACCOUNT, accessToken, null);
    }

    /**
     * Changes the username.
     *
     * @param  accessToken     the access token.
     * @param  username        the new username.
     * @param  currentPassword the password in force.
     * @return                 the answer.
     */
    public AccountAnswer changeUsername(final String accessToken, final String username, final String currentPassword) {

        return api.send(HttpMethod.POST, AccountRoutes.USERNAME_CHANGE, accessToken,
            JsonBodies.pair(USERNAME, username) + "," + JsonBodies.pair(CURRENT_PASSWORD, currentPassword));
    }

    /**
     * Starts a change of address.
     *
     * @param  accessToken     the access token.
     * @param  email           the new address.
     * @param  currentPassword the password in force.
     * @return                 the answer.
     */
    public
        AccountAnswer requestEmailChange(final String accessToken, final String email, final String currentPassword) {

        return api.send(HttpMethod.POST, AccountRoutes.EMAIL_CHANGE, accessToken,
            JsonBodies.pair(EMAIL, email) + "," + JsonBodies.pair(CURRENT_PASSWORD, currentPassword));
    }

    /**
     * Completes a change of address.
     *
     * @param  accessToken the access token.
     * @param  code        the code sent to the new address.
     * @return             the answer.
     */
    public AccountAnswer confirmEmailChange(final String accessToken, final String code) {

        return api.send(HttpMethod.POST, AccountRoutes.EMAIL_CHANGE_CONFIRM, accessToken, JsonBodies.pair(CODE, code));
    }

    /**
     * Reverts a change of address its owner did not make.
     *
     * @param  code the code from the notice to the old address.
     * @return      the answer.
     */
    public AccountAnswer reportEmailChange(final String code) {

        return api.send(HttpMethod.POST, AccountRoutes.EMAIL_CHANGE_REPORT, null, JsonBodies.pair(CODE, code));
    }

    /**
     * What a change of password is given.
     *
     * @param current     the password in force.
     * @param code        the mailed code.
     * @param replacement the new password.
     */
    public record PasswordChange(String current, String code, String replacement) {

        @Override
        public String toString() {

            return "PasswordChange[]";
        }
    }
}
