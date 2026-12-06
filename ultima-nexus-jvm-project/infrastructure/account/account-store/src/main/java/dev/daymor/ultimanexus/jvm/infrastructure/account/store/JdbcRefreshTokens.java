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

import java.sql.Types;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.Flow;

import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.simple.JdbcClient;

import dev.daymor.ultimanexus.jvm.application.contract.account.RefreshTokens;
import dev.daymor.ultimanexus.jvm.application.contract.account.StoredRefreshToken;

/**
 * The refresh token store over the module's {@code account_refresh_token} table, for the blocking stack.
 *
 * <p>
 * {@link #claim} is one conditional {@code UPDATE}: whichever concurrent call changes the row spends the token, and
 * the others see no change.
 * </p>
 *
 * {@snippet :
 *
 * RefreshTokens tokens = new JdbcRefreshTokens(client);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class JdbcRefreshTokens implements RefreshTokens {

    /** Runs the statements. */
    private final JdbcClient client;

    /**
     * Creates the store.
     *
     * @param client runs the statements.
     */
    public JdbcRefreshTokens(final JdbcClient client) {

        this.client = Objects.requireNonNull(client, "client");
    }

    @Override
    public Flow.Publisher<Void> save(final StoredRefreshToken token) {

        return BlockingPublishers.run(() -> {

            client.sql(AccountSql.INSERT_TOKEN)
                .param(AccountSql.ID, UUID.randomUUID())
                .param(AccountSql.ACCOUNT, token.accountId())
                .param(AccountSql.FAMILY, token.familyId())
                .param(AccountSql.HASH, token.tokenHash())
                .param("expires", AccountSql.toDatabase(token.expiresAt()))
                .param("familyExpires", AccountSql.toDatabase(token.familyExpiresAt()))
                .param("rotated", rotatedColumn(token), Types.TIMESTAMP_WITH_TIMEZONE)
                .param("revoked", token.revoked())
                .update();
        });
    }

    @Override
    public Flow.Publisher<StoredRefreshToken> findByHash(final String tokenHash) {

        return BlockingPublishers
            .call(() -> client.sql(AccountSql.TOKEN_BY_HASH).param(AccountSql.HASH, tokenHash).query((rs, index) -> {

                final OffsetDateTime rotated = rs.getObject(AccountSql.ROTATED_AT, OffsetDateTime.class);
                Instant rotatedAt = null;

                if (rotated != null) {

                    rotatedAt = rotated.toInstant();
                }
                return new StoredRefreshToken(rs.getObject(AccountSql.ACCOUNT_ID, UUID.class),
                    rs.getObject(AccountSql.FAMILY_ID, UUID.class), rs.getString(AccountSql.TOKEN_HASH),
                    rs.getObject(AccountSql.EXPIRES_AT, OffsetDateTime.class).toInstant(),
                    rs.getObject(AccountSql.FAMILY_EXPIRES_AT, OffsetDateTime.class).toInstant(), rotatedAt,
                    rs.getBoolean(AccountSql.REVOKED));
            }).optional().orElse(null));
    }

    @Override
    public Flow.Publisher<Boolean> claim(final String tokenHash, final Instant now) {

        return BlockingPublishers.call(() -> client.sql(AccountSql.CLAIM_TOKEN)
            .param(AccountSql.NOW, AccountSql.toDatabase(now))
            .param(AccountSql.HASH, tokenHash)
            .update()
            > 0);
    }

    @Override
    public Flow.Publisher<Void> revokeFamily(final UUID familyId) {

        return BlockingPublishers
            .run(() -> client.sql(AccountSql.REVOKE_FAMILY).param(AccountSql.FAMILY, familyId).update());
    }

    @Override
    public Flow.Publisher<Void> revokeAllOf(final UUID accountId) {

        return BlockingPublishers
            .run(() -> client.sql(AccountSql.REVOKE_ACCOUNT).param(AccountSql.ACCOUNT, accountId).update());
    }

    @Override
    public Flow.Publisher<Void> deleteAllOf(final UUID accountId) {

        return BlockingPublishers
            .run(() -> client.sql(AccountSql.DELETE_TOKENS_OF).param(AccountSql.ACCOUNT, accountId).update());
    }

    private static @Nullable OffsetDateTime rotatedColumn(final StoredRefreshToken token) {

        final Instant rotated = token.rotatedAt();

        if (rotated == null) {

            return null;
        }
        return AccountSql.toDatabase(rotated);
    }
}
