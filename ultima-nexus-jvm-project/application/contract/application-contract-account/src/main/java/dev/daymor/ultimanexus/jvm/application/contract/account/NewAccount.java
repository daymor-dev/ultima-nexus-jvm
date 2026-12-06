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

import org.jspecify.annotations.Nullable;

/**
 * An account to be created.
 *
 * <p>
 * The directory assigns the identifier and the creation time, so a store cannot be handed a clash and a caller
 * cannot choose the subject of its own token.
 * </p>
 *
 * {@snippet :
 *
 * NewAccount account = new NewAccount("malcolm", "m@example.org", AccountStatus.PENDING, hash, Set.of("USER"), null);
 * }
 *
 * @param  username        the sign-in name.
 * @param  email           the address, or {@code null}.
 * @param  status          the initial status.
 * @param  passwordHash    the hash of the first password, or {@code null} for an account created by a federated
 *                         sign-in.
 * @param  roles           the roles granted.
 * @param  emailVerifiedAt when the address was already confirmed, or {@code null}.
 * @author                 Malcolm Rozé
 * @since                  0.9.0
 */
public record NewAccount(
    String username, @Nullable String email, AccountStatus status, @Nullable String passwordHash, Set<String> roles,
    @Nullable Instant emailVerifiedAt) {

    /**
     * Canonical constructor with the required components and an immutable copy of the roles.
     *
     * @param username        the sign-in name.
     * @param email           the address, if any.
     * @param status          the initial status.
     * @param passwordHash    the hash of the first password, if any.
     * @param roles           the roles.
     * @param emailVerifiedAt when the address was confirmed, if it was.
     */
    public NewAccount {

        Objects.requireNonNull(username, "username");
        Objects.requireNonNull(status, "status");
        roles = Set.copyOf(roles);
    }

    @Override
    public String toString() {

        return "NewAccount[username=" + username + ", status=" + status + "]";
    }
}
