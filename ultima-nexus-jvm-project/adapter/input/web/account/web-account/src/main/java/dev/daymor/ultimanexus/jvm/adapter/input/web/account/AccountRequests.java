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

import org.jspecify.annotations.Nullable;

/**
 * The JSON bodies of the account routes.
 *
 * <p>
 * Every component may arrive missing, so the controllers read them through {@link Fields}, which answers a missing
 * or over-long one with a refusal that names the field. No secret appears in a {@code toString}.
 * </p>
 *
 * {@snippet :
 *
 * AccountRequests.SignIn body = new AccountRequests.SignIn("malcolm", password);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public interface AccountRequests {

    /**
     * Credentials.
     *
     * @param username the username.
     * @param password the password.
     */
    record SignIn(@Nullable String username, @Nullable String password) {

        @Override
        public String toString() {

            return "SignIn[username=" + username + "]";
        }
    }

    /**
     * A refresh token held by a native client; a browser sends none.
     *
     * @param refreshToken the refresh token, or {@code null} for a browser.
     */
    record Refresh(@Nullable String refreshToken) {

        @Override
        public String toString() {

            return "Refresh[]";
        }
    }

    /**
     * A registration.
     *
     * @param username the username.
     * @param email    the address.
     * @param password the password.
     */
    record Register(@Nullable String username, @Nullable String email, @Nullable String password) {

        @Override
        public String toString() {

            return "Register[username=" + username + "]";
        }
    }

    /**
     * A code from a mail.
     *
     * @param code the code as typed.
     */
    record Code(@Nullable String code) {

        @Override
        public String toString() {

            return "Code[]";
        }
    }

    /**
     * An address.
     *
     * @param email the address.
     */
    record Email(@Nullable String email) {

        @Override
        public String toString() {

            return "Email[]";
        }
    }

    /**
     * A reset of the password with the mailed code.
     *
     * @param code        the code.
     * @param newPassword the new password.
     */
    record Reset(@Nullable String code, @Nullable String newPassword) {

        @Override
        public String toString() {

            return "Reset[]";
        }
    }

    /**
     * A change of the password.
     *
     * @param currentPassword the password in force.
     * @param code            the mailed code.
     * @param newPassword     the new password.
     */
    record ChangePassword(@Nullable String currentPassword, @Nullable String code, @Nullable String newPassword) {

        @Override
        public String toString() {

            return "ChangePassword[]";
        }
    }

    /**
     * The first password of an account that has none.
     *
     * @param newPassword the password.
     */
    record NewPassword(@Nullable String newPassword) {

        @Override
        public String toString() {

            return "NewPassword[]";
        }
    }

    /**
     * A proof of the current password.
     *
     * @param password the password in force.
     */
    record Password(@Nullable String password) {

        @Override
        public String toString() {

            return "Password[]";
        }
    }

    /**
     * A change of username.
     *
     * @param username        the new username.
     * @param currentPassword the password in force, or {@code null} to rely on a recent sign-in.
     */
    record ChangeUsername(@Nullable String username, @Nullable String currentPassword) {

        @Override
        public String toString() {

            return "ChangeUsername[username=" + username + "]";
        }
    }

    /**
     * A change of address.
     *
     * @param email           the new address.
     * @param currentPassword the password in force, or {@code null} to rely on a recent sign-in.
     */
    record ChangeEmail(@Nullable String email, @Nullable String currentPassword) {

        @Override
        public String toString() {

            return "ChangeEmail[]";
        }
    }
}
