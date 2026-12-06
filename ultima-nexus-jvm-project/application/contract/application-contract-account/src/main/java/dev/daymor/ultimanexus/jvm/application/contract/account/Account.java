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

import java.time.Instant;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

/**
 * One local account as the module sees it.
 *
 * <p>
 * The stored password hash never leaves through {@link #toString()}: a record prints its components, and a hash
 * in a log line is a credential in a log.
 * </p>
 *
 * {@snippet :
 *
 * Account account = new Account(UUID.randomUUID(), "malcolm", "m@example.org", AccountStatus.ACTIVE, hash,
 *     Set.of("USER"), Instant.now());
 * }
 *
 * @param  id              the account's identifier, the token's subject; it never changes.
 * @param  username        the sign-in name; it may change, and is never a token's subject.
 * @param  email           the address, or {@code null} for an account without one.
 * @param  status          whether the account may sign in.
 * @param  passwordHash    the stored hash, or {@code null} for an account created by a federated sign-in that has
 *                         no password yet.
 * @param  roles           the roles granted.
 * @param  emailVerifiedAt when the address was confirmed, or {@code null}.
 * @author                 Malcolm Rozé
 * @since                  0.9.0
 */
public record Account(
    UUID id, String username, @Nullable String email, AccountStatus status, @Nullable String passwordHash,
    Set<String> roles, @Nullable Instant emailVerifiedAt) {

    /**
     * Canonical constructor with the required components and an immutable copy of the roles.
     *
     * @param id              the identifier.
     * @param username        the sign-in name.
     * @param email           the address, if any.
     * @param status          the status.
     * @param passwordHash    the stored hash, if any.
     * @param roles           the roles.
     * @param emailVerifiedAt when the address was confirmed, if it was.
     */
    public Account {

        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(username, "username");
        Objects.requireNonNull(status, "status");
        roles = Set.copyOf(roles);
    }

    /**
     * Whether the account has a password.
     *
     * {@snippet :
     *
     * boolean canSignInWithPassword = account.hasPassword();
     * }
     *
     * @return {@code true} when a hash is stored.
     */
    public boolean hasPassword() {

        return passwordHash != null;
    }

    /**
     * Whether the account has no address at all: it is reached by no mail and has no password-reset path until the
     * owner adds and confirms one.
     *
     * {@snippet :
     *
     * boolean noMail = account.emailless();
     * }
     *
     * @return {@code true} when no address is stored.
     */
    public boolean emailless() {

        return email == null;
    }

    @Override
    public String toString() {

        return "Account[id=" + id + ", username=" + username + ", status=" + status + "]";
    }
}
