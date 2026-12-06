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

import dev.daymor.ultimanexus.jvm.application.contract.account.RefreshTokens;
import dev.daymor.ultimanexus.jvm.application.contract.account.StoredRefreshToken;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * The refresh token store over the module's {@code account_refresh_token} table, for the reactive stack.
 *
 * <p>
 * {@link #claim} is one conditional {@code UPDATE}: whichever concurrent call changes the row spends the token, and
 * the others see no change.
 * </p>
 *
 * {@snippet :
 *
 * RefreshTokens tokens = new R2dbcRefreshTokens(client);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class R2dbcRefreshTokens implements RefreshTokens {

    /** The bind of when the token was spent. */
    private static final String ROTATED = "rotated";

    /** Runs the statements. */
    private final DatabaseClient client;

    /**
     * Creates the store.
     *
     * @param client runs the statements.
     */
    public R2dbcRefreshTokens(final DatabaseClient client) {

        this.client = Objects.requireNonNull(client, "client");
    }

    @Override
    public Flow.Publisher<Void> save(final StoredRefreshToken token) {

        DatabaseClient.GenericExecuteSpec spec = client.sql(AccountSql.INSERT_TOKEN)
            .bind(AccountSql.ID, UUID.randomUUID())
            .bind(AccountSql.ACCOUNT, token.accountId())
            .bind(AccountSql.FAMILY, token.familyId())
            .bind(AccountSql.HASH, token.tokenHash())
            .bind("expires", AccountSql.toDatabase(token.expiresAt()))
            .bind("familyExpires", AccountSql.toDatabase(token.familyExpiresAt()))
            .bind("revoked", token.revoked());
        final Instant rotated = token.rotatedAt();

        if (rotated == null) {

            spec = spec.bindNull(ROTATED, OffsetDateTime.class);
        } else {

            spec = spec.bind(ROTATED, AccountSql.toDatabase(rotated));
        }
        return ReactorFlow.toFlow(spec.then());
    }

    @Override
    public Flow.Publisher<StoredRefreshToken> findByHash(final String tokenHash) {

        return ReactorFlow.toFlow(client.sql(AccountSql.TOKEN_BY_HASH)
            .bind(AccountSql.HASH, tokenHash)
            .map(row -> new StoredRefreshToken(Objects.requireNonNull(row.get(AccountSql.ACCOUNT_ID, UUID.class)),
                Objects.requireNonNull(row.get(AccountSql.FAMILY_ID, UUID.class)),
                Objects.requireNonNull(row.get(AccountSql.TOKEN_HASH, String.class)),
                Objects.requireNonNull(row.get(AccountSql.EXPIRES_AT, OffsetDateTime.class)).toInstant(),
                Objects.requireNonNull(row.get(AccountSql.FAMILY_EXPIRES_AT, OffsetDateTime.class)).toInstant(),
                instant(row.get(AccountSql.ROTATED_AT, OffsetDateTime.class)),
                Boolean.TRUE.equals(row.get(AccountSql.REVOKED, Boolean.class))))
            .one());
    }

    @Override
    public Flow.Publisher<Boolean> claim(final String tokenHash, final Instant now) {

        return ReactorFlow.toFlow(client.sql(AccountSql.CLAIM_TOKEN)
            .bind(AccountSql.NOW, AccountSql.toDatabase(now))
            .bind(AccountSql.HASH, tokenHash)
            .fetch()
            .rowsUpdated()
            .map(updated -> updated > 0));
    }

    @Override
    public Flow.Publisher<Void> revokeFamily(final UUID familyId) {

        return ReactorFlow.toFlow(client.sql(AccountSql.REVOKE_FAMILY).bind(AccountSql.FAMILY, familyId).then());
    }

    @Override
    public Flow.Publisher<Void> revokeAllOf(final UUID accountId) {

        return ReactorFlow.toFlow(client.sql(AccountSql.REVOKE_ACCOUNT).bind(AccountSql.ACCOUNT, accountId).then());
    }

    @Override
    public Flow.Publisher<Void> deleteAllOf(final UUID accountId) {

        return ReactorFlow.toFlow(client.sql(AccountSql.DELETE_TOKENS_OF).bind(AccountSql.ACCOUNT, accountId).then());
    }

    private static @Nullable Instant instant(final @Nullable OffsetDateTime value) {

        if (value == null) {

            return null;
        }
        return value.toInstant();
    }
}
