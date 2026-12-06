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

package dev.daymor.ultimanexus.jvm.adapter.input.web.account;

import java.util.List;

/**
 * The routes of the local account module, relative to the mount path.
 *
 * <p>
 * The one list both controllers and the security configuration read, so a route cannot be served without the
 * security configuration knowing whether it is public.
 * </p>
 *
 * {@snippet :
 *
 * List<String> open = AccountRoutes.publicRoutes();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class AccountRoutes {

    /** Opens a session with a username and a password. */
    public static final String SIGN_IN = "/sign-in";

    /** Renews a session. */
    public static final String REFRESH = "/refresh";

    /** Ends the session of one refresh token. */
    public static final String SIGN_OUT = "/sign-out";

    /** Ends every session of the signed-in account. */
    public static final String SIGN_OUT_ALL = "/sign-out-all";

    /** Proves the password again. */
    public static final String REAUTHENTICATE = "/reauthenticate";

    /** Registers an account. */
    public static final String REGISTER = "/register";

    /** Confirms an address with the mailed code. */
    public static final String EMAIL_VERIFY = "/email/verify";

    /** Mails a new confirmation code. */
    public static final String EMAIL_RESEND = "/email/resend";

    /** Mails a password reset code. */
    public static final String PASSWORD_FORGOT = "/password/forgot";

    /** Sets a new password with the mailed code. */
    public static final String PASSWORD_RESET = "/password/reset";

    /** Mails the code that confirms a change of password. */
    public static final String PASSWORD_CHANGE_CODE = "/password/change/code";

    /** Changes the password. */
    public static final String PASSWORD_CHANGE = "/password/change";

    /** Gives an account its first password. */
    public static final String PASSWORD_SET = "/password/set";

    /** The profile and the deletion of the signed-in account. */
    public static final String ACCOUNT = "/account";

    /** The providers linked to the signed-in account. */
    public static final String PROVIDERS = "/account/providers";

    /** One provider linked to the signed-in account; {@code DELETE} removes it. */
    public static final String PROVIDER = "/account/providers/{provider}";

    /** Changes the username. */
    public static final String USERNAME_CHANGE = "/username/change";

    /** Starts a change of address. */
    public static final String EMAIL_CHANGE = "/email/change";

    /** Completes a change of address. */
    public static final String EMAIL_CHANGE_CONFIRM = "/email/change/confirm";

    /** Reverts a change of address its owner did not make. */
    public static final String EMAIL_CHANGE_REPORT = "/email/change/report";

    /** The pattern matching every route below the mount path. */
    public static final String ALL = "/**";

    private AccountRoutes() {

        // Not instantiable
    }

    /**
     * The routes reachable without an access token: they issue the credentials, or are proved by a secret the request
     * itself carries.
     *
     * @return the routes, relative to the mount path.
     */
    public static List<String> publicRoutes() {

        return List.of(SIGN_IN, REFRESH, SIGN_OUT, REGISTER, EMAIL_VERIFY, EMAIL_RESEND, PASSWORD_FORGOT,
            PASSWORD_RESET, EMAIL_CHANGE_REPORT);
    }
}
