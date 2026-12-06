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

package dev.daymor.ultimanexus.jvm.infrastructure.account.store;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.Flow;

import org.springframework.r2dbc.core.DatabaseClient;

import dev.daymor.ultimanexus.jvm.application.contract.account.SignInSessions;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * The sign-in session store over the module's {@code account_sign_in} table, for the reactive stack.
 *
 * {@snippet :
 *
 * SignInSessions sessions = new R2dbcSignInSessions(client);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class R2dbcSignInSessions implements SignInSessions {

    /** Runs the statements. */
    private final DatabaseClient client;

    /**
     * Creates the store.
     *
     * @param client runs the statements.
     */
    public R2dbcSignInSessions(final DatabaseClient client) {

        this.client = Objects.requireNonNull(client, "client");
    }

    @Override
    public Flow.Publisher<Void> begin(final UUID familyId, final UUID accountId, final Instant at) {

        return ReactorFlow.toFlow(client.sql(AccountSql.INSERT_SIGN_IN)
            .bind(AccountSql.ID, familyId)
            .bind(AccountSql.ACCOUNT, accountId)
            .bind(AccountSql.AT, AccountSql.toDatabase(at))
            .then());
    }

    @Override
    public Flow.Publisher<Instant> authenticatedAt(final UUID familyId) {

        return ReactorFlow.toFlow(client.sql(AccountSql.SIGN_IN_TIME)
            .bind(AccountSql.ID, familyId)
            .map(row -> Objects.requireNonNull(row.get(AccountSql.AUTHENTICATED_AT, OffsetDateTime.class)).toInstant())
            .one());
    }

    @Override
    public Flow.Publisher<Boolean> markAuthenticated(final UUID familyId, final UUID accountId, final Instant at) {

        return ReactorFlow.toFlow(client.sql(AccountSql.MARK_SIGN_IN)
            .bind(AccountSql.AT, AccountSql.toDatabase(at))
            .bind(AccountSql.ID, familyId)
            .bind(AccountSql.ACCOUNT, accountId)
            .fetch()
            .rowsUpdated()
            .map(updated -> updated > 0));
    }

    @Override
    public Flow.Publisher<Void> deleteAllOf(final UUID accountId) {

        return ReactorFlow.toFlow(client.sql(AccountSql.DELETE_SIGN_INS_OF).bind(AccountSql.ACCOUNT, accountId).then());
    }
}
