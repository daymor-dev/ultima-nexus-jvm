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

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.Flow;

import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.simple.JdbcClient;

import dev.daymor.ultimanexus.jvm.application.contract.account.OneTimeTokens;
import dev.daymor.ultimanexus.jvm.application.contract.account.StoredOneTimeToken;

/**
 * The one-time codes over JDBC, for the servlet stack.
 *
 * <p>
 * A code is redeemed by one conditional {@code UPDATE}: of any number of concurrent requests presenting it exactly
 * one sees a row updated. Each call runs on the subscribing thread.
 * </p>
 *
 * {@snippet :
 *
 * OneTimeTokens tokens = new JdbcOneTimeTokens(JdbcClient.create(dataSource));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class JdbcOneTimeTokens implements OneTimeTokens {

    /** The JDBC client. */
    private final JdbcClient client;

    /**
     * Creates the store.
     *
     * @param client the JDBC client.
     */
    public JdbcOneTimeTokens(final JdbcClient client) {

        this.client = Objects.requireNonNull(client, "client");
    }

    @Override
    public Flow.Publisher<Void> save(final StoredOneTimeToken token) {

        return BlockingPublishers.run(() -> client.sql(AccountSql.INSERT_ONE_TIME)
            .param(AccountSql.ID, UUID.randomUUID())
            .param(AccountSql.ACCOUNT, token.accountId())
            .param(AccountSql.PURPOSE, token.purpose())
            .param(AccountSql.HASH, token.tokenHash())
            .param(AccountSql.EXPIRES, AccountSql.toDatabase(token.expiresAt()))
            .param(AccountSql.CONSUMED, consumedColumn(token), Types.TIMESTAMP_WITH_TIMEZONE)
            .param(AccountSql.EMAIL, token.email(), Types.VARCHAR)
            .param(AccountSql.CREATED, AccountSql.toDatabase(token.createdAt()))
            .update());
    }

    @Override
    public Flow.Publisher<StoredOneTimeToken> findByHash(final String tokenHash) {

        return BlockingPublishers.call(() -> client.sql(AccountSql.ONE_TIME_BY_HASH)
            .param(AccountSql.HASH, tokenHash)
            .query((rs, index) -> stored(rs))
            .optional()
            .orElse(null));
    }

    @Override
    public Flow.Publisher<StoredOneTimeToken> findOpen(final UUID accountId, final String purpose, final Instant now) {

        return BlockingPublishers.call(() -> client.sql(AccountSql.OPEN_ONE_TIME)
            .param(AccountSql.ACCOUNT, accountId)
            .param(AccountSql.PURPOSE, purpose)
            .param(AccountSql.NOW, AccountSql.toDatabase(now))
            .query((rs, index) -> stored(rs))
            .optional()
            .orElse(null));
    }

    @Override
    public Flow.Publisher<Boolean> claim(final String tokenHash, final String purpose, final Instant now) {

        return BlockingPublishers.call(() -> client.sql(AccountSql.CLAIM_ONE_TIME)
            .param(AccountSql.NOW, AccountSql.toDatabase(now))
            .param(AccountSql.HASH, tokenHash)
            .param(AccountSql.PURPOSE, purpose)
            .update()
            > 0);
    }

    @Override
    public Flow.Publisher<Void> supersede(final UUID accountId, final String purpose, final Instant now) {

        return BlockingPublishers.run(() -> client.sql(AccountSql.SUPERSEDE_ONE_TIME)
            .param(AccountSql.NOW, AccountSql.toDatabase(now))
            .param(AccountSql.ACCOUNT, accountId)
            .param(AccountSql.PURPOSE, purpose)
            .update());
    }

    @Override
    public Flow.Publisher<Instant> latestIssuedAt(final UUID accountId, final String purpose) {

        return BlockingPublishers.call(() -> {

            final OffsetDateTime latest = client.sql(AccountSql.LATEST_ONE_TIME)
                .param(AccountSql.ACCOUNT, accountId)
                .param(AccountSql.PURPOSE, purpose)
                .query((rs, index) -> rs.getObject(1, OffsetDateTime.class))
                .optional()
                .orElse(null);

            if (latest == null) {

                return null;
            }
            return latest.toInstant();
        });
    }

    @Override
    public Flow.Publisher<Void> deleteAllOf(final UUID accountId) {

        return BlockingPublishers
            .run(() -> client.sql(AccountSql.DELETE_ONE_TIME_OF).param(AccountSql.ACCOUNT, accountId).update());
    }

    private static StoredOneTimeToken stored(final ResultSet rs) throws SQLException {

        final OffsetDateTime consumed = rs.getObject(AccountSql.CONSUMED_AT, OffsetDateTime.class);
        Instant consumedAt = null;

        if (consumed != null) {

            consumedAt = consumed.toInstant();
        }
        return new StoredOneTimeToken(rs.getObject(AccountSql.ACCOUNT_ID, UUID.class), rs.getString(AccountSql.PURPOSE),
            rs.getString(AccountSql.TOKEN_HASH), rs.getObject(AccountSql.EXPIRES_AT, OffsetDateTime.class).toInstant(),
            consumedAt, rs.getString(AccountSql.EMAIL),
            rs.getObject(AccountSql.CREATED_AT, OffsetDateTime.class).toInstant());
    }

    private static @Nullable OffsetDateTime consumedColumn(final StoredOneTimeToken token) {

        final Instant consumed = token.consumedAt();

        if (consumed == null) {

            return null;
        }
        return AccountSql.toDatabase(consumed);
    }
}
