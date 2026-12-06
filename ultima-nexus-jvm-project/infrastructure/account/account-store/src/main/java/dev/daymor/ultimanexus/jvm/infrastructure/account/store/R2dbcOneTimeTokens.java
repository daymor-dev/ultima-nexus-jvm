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
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Flow;

import io.r2dbc.spi.Readable;
import org.jspecify.annotations.Nullable;
import org.springframework.r2dbc.core.DatabaseClient;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.account.OneTimeTokens;
import dev.daymor.ultimanexus.jvm.application.contract.account.StoredOneTimeToken;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * The one-time codes over R2DBC, for the reactive stack.
 *
 * <p>
 * A code is redeemed by one conditional {@code UPDATE}: of any number of concurrent requests presenting it exactly
 * one sees a row updated.
 * </p>
 *
 * {@snippet :
 *
 * OneTimeTokens tokens = new R2dbcOneTimeTokens(DatabaseClient.create(connectionFactory));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class R2dbcOneTimeTokens implements OneTimeTokens {

    /** The database client. */
    private final DatabaseClient client;

    /**
     * Creates the store.
     *
     * @param client the database client.
     */
    public R2dbcOneTimeTokens(final DatabaseClient client) {

        this.client = Objects.requireNonNull(client, "client");
    }

    @Override
    public Flow.Publisher<Void> save(final StoredOneTimeToken token) {

        DatabaseClient.GenericExecuteSpec spec = client.sql(AccountSql.INSERT_ONE_TIME)
            .bind(AccountSql.ID, UUID.randomUUID())
            .bind(AccountSql.ACCOUNT, token.accountId())
            .bind(AccountSql.PURPOSE, token.purpose())
            .bind(AccountSql.HASH, token.tokenHash())
            .bind(AccountSql.EXPIRES, AccountSql.toDatabase(token.expiresAt()))
            .bind(AccountSql.CREATED, AccountSql.toDatabase(token.createdAt()));
        final Instant consumed = token.consumedAt();

        if (consumed == null) {

            spec = spec.bindNull(AccountSql.CONSUMED, OffsetDateTime.class);
        } else {

            spec = spec.bind(AccountSql.CONSUMED, AccountSql.toDatabase(consumed));
        }
        final String email = token.email();

        if (email == null) {

            spec = spec.bindNull(AccountSql.EMAIL, String.class);
        } else {

            spec = spec.bind(AccountSql.EMAIL, email);
        }
        return ReactorFlow.toFlow(spec.then());
    }

    @Override
    public Flow.Publisher<StoredOneTimeToken> findByHash(final String tokenHash) {

        return ReactorFlow.toFlow(client.sql(AccountSql.ONE_TIME_BY_HASH)
            .bind(AccountSql.HASH, tokenHash)
            .map(R2dbcOneTimeTokens::stored)
            .one());
    }

    @Override
    public Flow.Publisher<StoredOneTimeToken> findOpen(final UUID accountId, final String purpose, final Instant now) {

        return ReactorFlow.toFlow(client.sql(AccountSql.OPEN_ONE_TIME)
            .bind(AccountSql.ACCOUNT, accountId)
            .bind(AccountSql.PURPOSE, purpose)
            .bind(AccountSql.NOW, AccountSql.toDatabase(now))
            .map(R2dbcOneTimeTokens::stored)
            .first());
    }

    @Override
    public Flow.Publisher<Boolean> claim(final String tokenHash, final String purpose, final Instant now) {

        return ReactorFlow.toFlow(client.sql(AccountSql.CLAIM_ONE_TIME)
            .bind(AccountSql.NOW, AccountSql.toDatabase(now))
            .bind(AccountSql.HASH, tokenHash)
            .bind(AccountSql.PURPOSE, purpose)
            .fetch()
            .rowsUpdated()
            .map(updated -> updated > 0));
    }

    @Override
    public Flow.Publisher<Void> supersede(final UUID accountId, final String purpose, final Instant now) {

        return ReactorFlow.toFlow(client.sql(AccountSql.SUPERSEDE_ONE_TIME)
            .bind(AccountSql.NOW, AccountSql.toDatabase(now))
            .bind(AccountSql.ACCOUNT, accountId)
            .bind(AccountSql.PURPOSE, purpose)
            .then());
    }

    @Override
    public Flow.Publisher<Instant> latestIssuedAt(final UUID accountId, final String purpose) {

        return ReactorFlow.toFlow(client.sql(AccountSql.LATEST_ONE_TIME)
            .bind(AccountSql.ACCOUNT, accountId)
            .bind(AccountSql.PURPOSE, purpose)
            .map(row -> Optional.ofNullable(row.get(0, OffsetDateTime.class)))
            .one()
            .flatMap(latest -> Mono.justOrEmpty(latest.map(OffsetDateTime::toInstant))));
    }

    @Override
    public Flow.Publisher<Void> deleteAllOf(final UUID accountId) {

        return ReactorFlow.toFlow(client.sql(AccountSql.DELETE_ONE_TIME_OF).bind(AccountSql.ACCOUNT, accountId).then());
    }

    private static StoredOneTimeToken stored(final Readable row) {

        return new StoredOneTimeToken(Objects.requireNonNull(row.get(AccountSql.ACCOUNT_ID, UUID.class)),
            Objects.requireNonNull(row.get(AccountSql.PURPOSE, String.class)),
            Objects.requireNonNull(row.get(AccountSql.TOKEN_HASH, String.class)),
            Objects.requireNonNull(row.get(AccountSql.EXPIRES_AT, OffsetDateTime.class)).toInstant(),
            instant(row.get(AccountSql.CONSUMED_AT, OffsetDateTime.class)), row.get(AccountSql.EMAIL, String.class),
            Objects.requireNonNull(row.get(AccountSql.CREATED_AT, OffsetDateTime.class)).toInstant());
    }

    private static @Nullable Instant instant(final @Nullable OffsetDateTime value) {

        if (value == null) {

            return null;
        }
        return value.toInstant();
    }
}
