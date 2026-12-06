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
import java.util.Set;

import org.jspecify.annotations.Nullable;

/**
 * The first administrator, created from configuration while there are no accounts.
 *
 * <p>
 * The password never appears in {@link #toString()}.
 * </p>
 *
 * {@snippet :
 *
 * BootstrapAdministrator admin = new BootstrapAdministrator("admin", "admin@example.org", password, Set.of("ADMIN"));
 * }
 *
 * @param  username the sign-in name.
 * @param  email    the address, or {@code null}.
 * @param  password the initial password; it must meet the same policy as every other account's.
 * @param  roles    the roles granted.
 * @author          Malcolm Rozé
 * @since           0.9.0
 */
public record BootstrapAdministrator(String username, @Nullable String email, String password, Set<String> roles) {

    /**
     * Canonical constructor with the required components and an immutable copy of the roles.
     *
     * @param username the sign-in name.
     * @param email    the address, if any.
     * @param password the initial password.
     * @param roles    the roles.
     */
    public BootstrapAdministrator {

        Objects.requireNonNull(username, "username");
        Objects.requireNonNull(password, "password");
        roles = Set.copyOf(roles);
    }

    @Override
    public String toString() {

        return "BootstrapAdministrator[username=" + username + "]";
    }
}
