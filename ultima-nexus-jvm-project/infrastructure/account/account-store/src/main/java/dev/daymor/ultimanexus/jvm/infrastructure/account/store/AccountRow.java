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

package dev.daymor.ultimanexus.jvm.infrastructure.account.store;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.account.Account;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountStatus;

/**
 * One account row, before its roles are read.
 *
 * {@snippet :
 *
 * Account account = row.withRoles(Set.of("USER"));
 * }
 *
 * @param  id         the identifier.
 * @param  username   the username.
 * @param  email      the address.
 * @param  status     the status.
 * @param  hash       the password hash.
 * @param  verifiedAt when the address was confirmed.
 * @author            Malcolm Rozé
 * @since             0.9.0
 */
record AccountRow(
    UUID id, String username, @Nullable String email, AccountStatus status, @Nullable String hash,
    @Nullable Instant verifiedAt) {

    Account withRoles(final Set<String> roles) {

        return new Account(id, username, email, status, hash, roles, verifiedAt);
    }

    static @Nullable Instant instant(final @Nullable OffsetDateTime value) {

        if (value == null) {

            return null;
        }
        return value.toInstant();
    }

    static @Nullable OffsetDateTime column(final @Nullable Instant value) {

        if (value == null) {

            return null;
        }
        return AccountSql.toDatabase(value);
    }
}
