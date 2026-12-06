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

import org.springframework.jdbc.core.simple.JdbcClient;

import dev.daymor.ultimanexus.jvm.application.contract.account.SignInState;
import dev.daymor.ultimanexus.jvm.application.contract.account.SignInStates;

/**
 * The sign-in state store over the module's {@code account_sign_in_state} table, for the blocking stack.
 *
 * <p>
 * The counter and the generation move by one upsert that answers the new value, so parallel failures all count and
 * two sign-out-everywhere calls never produce the same generation.
 * </p>
 *
 * {@snippet :
 *
 * SignInStates states = new JdbcSignInStates(client);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class JdbcSignInStates implements SignInStates {

    /** Runs the statements. */
    private final JdbcClient client;

    /**
     * Creates the store.
     *
     * @param client runs the statements.
     */
    public JdbcSignInStates(final JdbcClient client) {

        this.client = Objects.requireNonNull(client, "client");
    }

    @Override
    public Flow.Publisher<SignInState> current(final UUID accountId) {

        return BlockingPublishers
            .call(() -> client.sql(AccountSql.STATE_OF).param(AccountSql.ID, accountId).query((rs, index) -> {

                final OffsetDateTime locked = rs.getObject(AccountSql.LOCKED_UNTIL, OffsetDateTime.class);
                Instant lockedUntil = null;

                if (locked != null) {

                    lockedUntil = locked.toInstant();
                }
                return new SignInState(accountId, rs.getInt(AccountSql.FAILED_ATTEMPTS), lockedUntil,
                    rs.getLong(AccountSql.TOKEN_VERSION));
            }).optional().orElseGet(() -> SignInState.initial(accountId)));
    }

    @Override
    public Flow.Publisher<Integer> incrementFailures(final UUID accountId) {

        return BlockingPublishers.call(() -> client.sql(AccountSql.INCREMENT_FAILURES)
            .param(AccountSql.ID, accountId)
            .query(Integer.class)
            .single());
    }

    @Override
    public Flow.Publisher<Void> lockUntil(final UUID accountId, final Instant until) {

        return BlockingPublishers.run(() -> client.sql(AccountSql.LOCK)
            .param("until", AccountSql.toDatabase(until))
            .param(AccountSql.ID, accountId)
            .update());
    }

    @Override
    public Flow.Publisher<Void> clearFailures(final UUID accountId) {

        return BlockingPublishers
            .run(() -> client.sql(AccountSql.CLEAR_FAILURES).param(AccountSql.ID, accountId).update());
    }

    @Override
    public Flow.Publisher<Long> advanceVersion(final UUID accountId) {

        return BlockingPublishers.call(
            () -> client.sql(AccountSql.ADVANCE_VERSION).param(AccountSql.ID, accountId).query(Long.class).single());
    }

    @Override
    public Flow.Publisher<Void> deleteOf(final UUID accountId) {

        return BlockingPublishers
            .run(() -> client.sql(AccountSql.DELETE_STATE_OF).param(AccountSql.ID, accountId).update());
    }
}
