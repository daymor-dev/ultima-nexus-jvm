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

import java.util.Optional;
import java.util.Set;

/**
 * What an application decides about its accounts: the roles a new account gets, who may register and who the first
 * administrator is.
 *
 * <p>
 * Every method has a default, so an application overrides only what differs: open registration, the role
 * {@code USER}, usernames of 3 to 64 characters and no bootstrap administrator.
 * </p>
 *
 * {@snippet :
 *
 * AccountPolicy policy = new AccountPolicy() {
 *
 *     public Set<String> defaultRoles() {
 *
 *         return Set.of("LISTENER");
 *     }
 * };
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public interface AccountPolicy {

    /** The shortest username the default policy accepts. */
    int USERNAME_MIN_LENGTH = 3;

    /** The longest username the default policy accepts. */
    int USERNAME_MAX_LENGTH = 64;

    /**
     * The roles a registering account is granted.
     *
     * @return the roles; {@code USER} by default.
     */
    default Set<String> defaultRoles() {

        return Set.of("USER");
    }

    /**
     * Whether anyone may register.
     *
     * @return {@code true} by default.
     */
    default boolean registrationOpen() {

        return true;
    }

    /**
     * Whether a federated sign-in whose provider gives no verified address creates an account without an address.
     *
     * <p>
     * Off by default: such a sign-in is refused. When on, the account is created emailless (no address, no reset
     * path, no mail) and is never matched to an existing account by the unverified address. Registration must also
     * be open.
     * </p>
     *
     * @return {@code false} by default.
     */
    default boolean emaillessFederatedAllowed() {

        return false;
    }

    /**
     * Why a username is not acceptable.
     *
     * @param  username the submitted username.
     * @return          the reason, or empty when the username is acceptable.
     */
    default Optional<String> usernameViolation(final String username) {

        if (username.length() < USERNAME_MIN_LENGTH || username.length() > USERNAME_MAX_LENGTH) {

            return Optional
                .of("The username must have " + USERNAME_MIN_LENGTH + " to " + USERNAME_MAX_LENGTH + " characters.");
        }

        if (!username.equals(username.strip())) {

            return Optional.of("The username must not start or end with a space.");
        }
        return Optional.empty();
    }

    /**
     * The first administrator, created while there are no accounts.
     *
     * @return the administrator, or empty for none, which is the default.
     */
    default Optional<BootstrapAdministrator> bootstrapAdministrator() {

        return Optional.empty();
    }
}
