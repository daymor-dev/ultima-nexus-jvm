/*
 * Copyright (C) 2025 daymor.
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

import java.util.Objects;

/**
 * A username and the password submitted for it.
 *
 * <p>
 * The password never appears in {@link #toString()}.
 * </p>
 *
 * {@snippet :
 *
 * SignInRequest request = new SignInRequest("malcolm", submittedPassword);
 * }
 *
 * @param  username the submitted username.
 * @param  password the submitted password, exactly as typed.
 * @author          Malcolm Rozé
 * @since           0.9.0
 */
public record SignInRequest(String username, String password) {

    /**
     * Canonical constructor enforcing the required components.
     *
     * @param username the submitted username.
     * @param password the submitted password.
     */
    public SignInRequest {

        Objects.requireNonNull(username, "username");
        Objects.requireNonNull(password, "password");
    }

    @Override
    public String toString() {

        return "SignInRequest[username=" + username + "]";
    }
}
