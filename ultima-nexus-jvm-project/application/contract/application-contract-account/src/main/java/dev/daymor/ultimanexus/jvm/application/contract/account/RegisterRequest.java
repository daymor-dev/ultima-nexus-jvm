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

package dev.daymor.ultimanexus.jvm.application.contract.account;

import java.util.Locale;
import java.util.Objects;

/**
 * What a person submits to register.
 *
 * <p>
 * The password never appears in {@link #toString()}, and neither does the address.
 * </p>
 *
 * {@snippet :
 *
 * RegisterRequest request = new RegisterRequest("malcolm", "m@example.org", password, Locale.ENGLISH);
 * }
 *
 * @param  username the sign-in name they chose.
 * @param  email    the address to confirm.
 * @param  password the password, exactly as typed.
 * @param  locale   the language their mails should be in.
 * @author          Malcolm Rozé
 * @since           0.9.0
 */
public record RegisterRequest(String username, String email, String password, Locale locale) {

    /**
     * Canonical constructor enforcing the required components.
     *
     * @param username the username.
     * @param email    the address.
     * @param password the password.
     * @param locale   the language of their mails.
     */
    public RegisterRequest {

        Objects.requireNonNull(username, "username");
        Objects.requireNonNull(email, "email");
        Objects.requireNonNull(password, "password");
        Objects.requireNonNull(locale, "locale");
    }

    @Override
    public String toString() {

        return "RegisterRequest[username=" + username + "]";
    }
}
