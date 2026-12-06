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

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.Flow;

import org.jspecify.annotations.Nullable;
import org.springframework.r2dbc.core.DatabaseClient;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedHandoff;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedIdentity;
import dev.daymor.ultimanexus.jvm.application.contract.security.ReactiveFederatedHandoffStore;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * The federated hand-off codes over R2DBC, for the reactive stack and for a cluster whose instances must redeem each
 * other's codes.
 *
 * <p>
 * A code is taken by one {@code UPDATE ... RETURNING}: of any number of concurrent takes exactly one sees the
 * hand-off, an expired or already taken code is refused like an unknown one, by completing empty. The table keeps the
 * hash of the code, never the code.
 * </p>
 *
 * {@snippet :
 *
 * ReactiveFederatedHandoffStore store
 *     = new R2dbcFederatedHandoffStore(DatabaseClient.create(connectionFactory), Clock.systemUTC());
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class R2dbcFederatedHandoffStore implements ReactiveFederatedHandoffStore {

    /** The database client. */
    private final DatabaseClient client;

    /** The clock expiry is measured against. */
    private final Clock clock;

    /**
     * Creates the store.
     *
     * @param client the database client.
     * @param clock  the clock expiry is measured against.
     */
    public R2dbcFederatedHandoffStore(final DatabaseClient client, final Clock clock) {

        this.client = Objects.requireNonNull(client, "client");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    @Override
    public Flow.Publisher<FederatedHandoff> save(final String codeHash, final FederatedHandoff handoff) {

        final FederatedIdentity identity = handoff.identity();
        DatabaseClient.GenericExecuteSpec spec = client.sql(HandoffSql.INSERT)
            .bind(HandoffSql.ID, UUID.randomUUID())
            .bind(HandoffSql.HASH, codeHash)
            .bind(HandoffSql.INTENT, handoff.intent().name())
            .bind(HandoffSql.CLIENT, handoff.clientId())
            .bind(HandoffSql.PROVIDER, identity.provider())
            .bind(HandoffSql.SUBJECT, identity.subject())
            .bind(HandoffSql.VERIFIED, identity.emailVerified())
            .bind(HandoffSql.CHALLENGE, handoff.codeChallenge())
            .bind(HandoffSql.REDIRECT, handoff.redirectUri())
            .bind(HandoffSql.EXPIRES, AccountSql.toDatabase(handoff.expiresAt()));
        spec = bindText(spec, HandoffSql.EMAIL, identity.email());
        spec = bindText(spec, HandoffSql.NAME, HandoffSql.storedName(identity.name()));

        return ReactorFlow.toFlow(spec.then().thenReturn(handoff));
    }

    @Override
    public Flow.Publisher<FederatedHandoff> take(final String codeHash) {

        final Mono<FederatedHandoff> taken = client.sql(HandoffSql.TAKE)
            .bind(HandoffSql.NOW, AccountSql.toDatabase(clock.instant()))
            .bind(HandoffSql.HASH, codeHash)
            .map(row -> HandoffSql.handoff(
                HandoffSql.identity(Objects.requireNonNull(row.get(HandoffSql.PROVIDER, String.class)),
                    Objects.requireNonNull(row.get(HandoffSql.SUBJECT, String.class)),
                    row.get(HandoffSql.EMAIL, String.class),
                    Boolean.TRUE.equals(row.get(HandoffSql.VERIFIED_COLUMN, Boolean.class)),
                    row.get(HandoffSql.NAME_COLUMN, String.class)),
                Objects.requireNonNull(row.get(HandoffSql.INTENT, String.class)),
                Objects.requireNonNull(row.get(HandoffSql.CLIENT_COLUMN, String.class)),
                Objects.requireNonNull(row.get(HandoffSql.REDIRECT_COLUMN, String.class)),
                Objects.requireNonNull(row.get(HandoffSql.CHALLENGE_COLUMN, String.class)),
                Objects.requireNonNull(row.get(HandoffSql.EXPIRES_COLUMN, OffsetDateTime.class)).toInstant()))
            .one();

        return ReactorFlow.toFlow(taken);
    }

    private static DatabaseClient.GenericExecuteSpec bindText(
        final DatabaseClient.GenericExecuteSpec spec, final String name, final @Nullable String value) {

        if (value == null) {

            return spec.bindNull(name, String.class);
        }
        return spec.bind(name, value);
    }
}
