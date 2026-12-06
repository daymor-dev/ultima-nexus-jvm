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

import dev.daymor.ultimanexus.jvm.application.contract.account.SignInSessions;

/**
 * The sign-in session store over the module's {@code account_sign_in} table, for the blocking stack.
 *
 * {@snippet :
 *
 * SignInSessions sessions = new JdbcSignInSessions(client);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class JdbcSignInSessions implements SignInSessions {

    /** Runs the statements. */
    private final JdbcClient client;

    /**
     * Creates the store.
     *
     * @param client runs the statements.
     */
    public JdbcSignInSessions(final JdbcClient client) {

        this.client = Objects.requireNonNull(client, "client");
    }

    @Override
    public Flow.Publisher<Void> begin(final UUID familyId, final UUID accountId, final Instant at) {

        return BlockingPublishers.run(() -> client.sql(AccountSql.INSERT_SIGN_IN)
            .param(AccountSql.ID, familyId)
            .param(AccountSql.ACCOUNT, accountId)
            .param(AccountSql.AT, AccountSql.toDatabase(at))
            .update());
    }

    @Override
    public Flow.Publisher<Instant> authenticatedAt(final UUID familyId) {

        return BlockingPublishers.call(() -> client.sql(AccountSql.SIGN_IN_TIME)
            .param(AccountSql.ID, familyId)
            .query((rs, index) -> rs.getObject(AccountSql.AUTHENTICATED_AT, OffsetDateTime.class).toInstant())
            .optional()
            .orElse(null));
    }

    @Override
    public Flow.Publisher<Boolean> markAuthenticated(final UUID familyId, final UUID accountId, final Instant at) {

        return BlockingPublishers.call(() -> client.sql(AccountSql.MARK_SIGN_IN)
            .param(AccountSql.AT, AccountSql.toDatabase(at))
            .param(AccountSql.ID, familyId)
            .param(AccountSql.ACCOUNT, accountId)
            .update()
            > 0);
    }

    @Override
    public Flow.Publisher<Void> deleteAllOf(final UUID accountId) {

        return BlockingPublishers
            .run(() -> client.sql(AccountSql.DELETE_SIGN_INS_OF).param(AccountSql.ACCOUNT, accountId).update());
    }
}
