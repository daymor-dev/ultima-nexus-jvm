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

import org.jspecify.annotations.Nullable;
import org.springframework.r2dbc.core.DatabaseClient;

import dev.daymor.ultimanexus.jvm.application.contract.account.SignInState;
import dev.daymor.ultimanexus.jvm.application.contract.account.SignInStates;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * The sign-in state store over the module's {@code account_sign_in_state} table, for the reactive stack.
 *
 * <p>
 * The counter and the generation move by one upsert that answers the new value, so parallel failures all count and
 * two sign-out-everywhere calls never produce the same generation.
 * </p>
 *
 * {@snippet :
 *
 * SignInStates states = new R2dbcSignInStates(client);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class R2dbcSignInStates implements SignInStates {

    /** Runs the statements. */
    private final DatabaseClient client;

    /**
     * Creates the store.
     *
     * @param client runs the statements.
     */
    public R2dbcSignInStates(final DatabaseClient client) {

        this.client = Objects.requireNonNull(client, "client");
    }

    @Override
    public Flow.Publisher<SignInState> current(final UUID accountId) {

        return ReactorFlow.toFlow(client.sql(AccountSql.STATE_OF)
            .bind(AccountSql.ID, accountId)
            .map(row -> new SignInState(accountId,
                Objects.requireNonNull(row.get(AccountSql.FAILED_ATTEMPTS, Integer.class)),
                instant(row.get(AccountSql.LOCKED_UNTIL, OffsetDateTime.class)),
                Objects.requireNonNull(row.get(AccountSql.TOKEN_VERSION, Long.class))))
            .one()
            .defaultIfEmpty(SignInState.initial(accountId)));
    }

    @Override
    public Flow.Publisher<Integer> incrementFailures(final UUID accountId) {

        return ReactorFlow.toFlow(client.sql(AccountSql.INCREMENT_FAILURES)
            .bind(AccountSql.ID, accountId)
            .map(row -> Objects.requireNonNull(row.get(0, Integer.class)))
            .one());
    }

    @Override
    public Flow.Publisher<Void> lockUntil(final UUID accountId, final Instant until) {

        return ReactorFlow.toFlow(client.sql(AccountSql.LOCK)
            .bind("until", AccountSql.toDatabase(until))
            .bind(AccountSql.ID, accountId)
            .then());
    }

    @Override
    public Flow.Publisher<Void> clearFailures(final UUID accountId) {

        return ReactorFlow.toFlow(client.sql(AccountSql.CLEAR_FAILURES).bind(AccountSql.ID, accountId).then());
    }

    @Override
    public Flow.Publisher<Long> advanceVersion(final UUID accountId) {

        return ReactorFlow.toFlow(client.sql(AccountSql.ADVANCE_VERSION)
            .bind(AccountSql.ID, accountId)
            .map(row -> Objects.requireNonNull(row.get(0, Long.class)))
            .one());
    }

    @Override
    public Flow.Publisher<Void> deleteOf(final UUID accountId) {

        return ReactorFlow.toFlow(client.sql(AccountSql.DELETE_STATE_OF).bind(AccountSql.ID, accountId).then());
    }

    private static @Nullable Instant instant(final @Nullable OffsetDateTime value) {

        if (value == null) {

            return null;
        }
        return value.toInstant();
    }
}
