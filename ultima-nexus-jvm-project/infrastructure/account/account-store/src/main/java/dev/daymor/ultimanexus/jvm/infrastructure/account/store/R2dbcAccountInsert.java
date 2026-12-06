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
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.springframework.r2dbc.core.DatabaseClient;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.account.NewAccount;

/**
 * The statements that write a new account and its roles, on the reactive stack.
 *
 * {@snippet :
 *
 * Mono<Void> written = R2dbcAccountInsert.of(client, id, account, Instant.now());
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class R2dbcAccountInsert {

    private R2dbcAccountInsert() {

        // Not instantiable
    }

    /**
     * Writes the account row, then one row per role.
     *
     * @param  client  runs the statements.
     * @param  id      the identifier of the new account.
     * @param  account the account to create.
     * @param  now     when it is created.
     * @return         a publisher completing once everything is written; the caller groups it in a transaction.
     */
    static Mono<Void> of(final DatabaseClient client, final UUID id, final NewAccount account, final Instant now) {

        DatabaseClient.GenericExecuteSpec spec = client.sql(AccountSql.INSERT_ACCOUNT)
            .bind(AccountSql.ID, id)
            .bind(AccountSql.USERNAME, account.username())
            .bind(AccountSql.STATUS, account.status().name())
            .bind(AccountSql.CREATED, AccountSql.toDatabase(now));

        spec = nullable(spec, AccountSql.EMAIL, account.email(), String.class);
        spec = nullable(spec, AccountSql.HASH, account.passwordHash(), String.class);

        spec = nullable(spec, AccountSql.VERIFIED, AccountRow.column(account.emailVerifiedAt()), OffsetDateTime.class);

        return spec.then()
            .thenMany(Flux.fromIterable(account.roles())
                .concatMap(role -> client.sql(AccountSql.INSERT_ROLE)
                    .bind(AccountSql.ID, id)
                    .bind(AccountSql.ROLE, role)
                    .then()))
            .then();
    }

    private static DatabaseClient.GenericExecuteSpec nullable(
        final DatabaseClient.GenericExecuteSpec spec, final String name, final @Nullable Object value,
        final Class<?> type) {

        if (value == null) {

            return spec.bindNull(name, type);
        }
        return spec.bind(name, value);
    }
}
