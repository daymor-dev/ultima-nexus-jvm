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

package dev.daymor.ultimanexus.jvm.infrastructure.account;

import java.time.Instant;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

/**
 * What an account shows its owner: who they are and, while a change of address waits for its code, which address.
 *
 * <p>
 * The providers an account signs in with are not part of it: {@link LinkedProviders} lists them with their dates and
 * whether each can be removed.
 * </p>
 *
 * {@snippet :
 *
 * boolean needsFirstPassword = !profile.passwordSet();
 * }
 *
 * @param  id            the account's identifier.
 * @param  username      the sign-in name.
 * @param  email         the address in force, or {@code null}.
 * @param  emailVerified whether the address was confirmed.
 * @param  passwordSet   whether the account has a password; an account made by a federated sign-in may not.
 * @param  roles         the roles granted.
 * @param  pendingEmail  the address a change was requested for and not yet confirmed, or {@code null}.
 * @author               Malcolm Rozé
 * @since                0.9.0
 */
public record AccountProfile(
    UUID id, String username, @Nullable String email, boolean emailVerified, boolean passwordSet, Set<String> roles,
    @Nullable PendingEmail pendingEmail) {

    /**
     * Canonical constructor with the required components and immutable copies.
     *
     * @param id            the identifier.
     * @param username      the username.
     * @param email         the address, if any.
     * @param emailVerified whether the address was confirmed.
     * @param passwordSet   whether the account has a password.
     * @param roles         the roles.
     * @param pendingEmail  the address awaiting its confirmation code, if any.
     */
    public AccountProfile {

        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(username, "username");
        roles = Set.copyOf(roles);
    }

    /**
     * Whether the account has no address: it gets no mail and has no password-reset path until one is added with
     * the change-address journey.
     *
     * {@snippet :
     *
     * boolean offerAddingAnAddress = profile.emailless();
     * }
     *
     * @return {@code true} when no address is in force.
     */
    public boolean emailless() {

        return email == null;
    }

    /**
     * An address a change was requested for, with the instant its code stops working.
     *
     * {@snippet :
     *
     * PendingEmail pending = new PendingEmail("new@example.org", Instant.parse("2026-10-25T12:30:00Z"));
     * }
     *
     * @param address   the address the code was mailed to.
     * @param expiresAt when that code stops working.
     */
    public record PendingEmail(String address, Instant expiresAt) {

        /**
         * Canonical constructor enforcing the required components.
         *
         * @param address   the address.
         * @param expiresAt when the code stops working.
         */
        public PendingEmail {

            Objects.requireNonNull(address, "address");
            Objects.requireNonNull(expiresAt, "expiresAt");
        }
    }
}
