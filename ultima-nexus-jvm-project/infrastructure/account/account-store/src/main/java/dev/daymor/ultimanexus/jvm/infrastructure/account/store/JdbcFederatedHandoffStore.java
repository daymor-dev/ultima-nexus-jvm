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
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.simple.JdbcClient;

import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedHandoff;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedHandoffStore;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedIdentity;

/**
 * The federated hand-off codes over JDBC, for the servlet stack and for a cluster whose instances must redeem each
 * other's codes.
 *
 * <p>
 * A code is taken by one {@code UPDATE ... RETURNING}: of any number of concurrent takes exactly one sees the
 * hand-off, an expired or already taken code is refused like an unknown one. The table keeps the hash of the code,
 * never the code.
 * </p>
 *
 * {@snippet :
 *
 * FederatedHandoffStore store = new JdbcFederatedHandoffStore(JdbcClient.create(dataSource), Clock.systemUTC());
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class JdbcFederatedHandoffStore implements FederatedHandoffStore {

    /** The JDBC client. */
    private final JdbcClient client;

    /** The clock expiry is measured against. */
    private final Clock clock;

    /**
     * Creates the store.
     *
     * @param client the JDBC client.
     * @param clock  the clock expiry is measured against.
     */
    public JdbcFederatedHandoffStore(final JdbcClient client, final Clock clock) {

        this.client = Objects.requireNonNull(client, "client");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    @Override
    public void save(final String codeHash, final FederatedHandoff handoff) {

        final FederatedIdentity identity = handoff.identity();
        client.sql(HandoffSql.INSERT)
            .param(HandoffSql.ID, UUID.randomUUID())
            .param(HandoffSql.HASH, codeHash)
            .param(HandoffSql.INTENT, handoff.intent().name())
            .param(HandoffSql.CLIENT, handoff.clientId())
            .param(HandoffSql.PROVIDER, identity.provider())
            .param(HandoffSql.SUBJECT, identity.subject())
            .param(HandoffSql.EMAIL, identity.email(), Types.VARCHAR)
            .param(HandoffSql.VERIFIED, identity.emailVerified())
            .param(HandoffSql.NAME, HandoffSql.storedName(identity.name()), Types.VARCHAR)
            .param(HandoffSql.CHALLENGE, handoff.codeChallenge())
            .param(HandoffSql.REDIRECT, handoff.redirectUri())
            .param(HandoffSql.EXPIRES, AccountSql.toDatabase(handoff.expiresAt()))
            .update();
    }

    @Override
    public @Nullable FederatedHandoff take(final String codeHash) {

        return client.sql(HandoffSql.TAKE)
            .param(HandoffSql.NOW, AccountSql.toDatabase(clock.instant()))
            .param(HandoffSql.HASH, codeHash)
            .query((rs, index) -> HandoffSql.handoff(
                HandoffSql.identity(rs.getString(HandoffSql.PROVIDER), rs.getString(HandoffSql.SUBJECT),
                    rs.getString(HandoffSql.EMAIL), rs.getBoolean(HandoffSql.VERIFIED_COLUMN),
                    rs.getString(HandoffSql.NAME_COLUMN)),
                rs.getString(HandoffSql.INTENT), rs.getString(HandoffSql.CLIENT_COLUMN),
                rs.getString(HandoffSql.REDIRECT_COLUMN), rs.getString(HandoffSql.CHALLENGE_COLUMN),
                rs.getObject(HandoffSql.EXPIRES_COLUMN, OffsetDateTime.class).toInstant()))
            .optional()
            .orElse(null);
    }
}
