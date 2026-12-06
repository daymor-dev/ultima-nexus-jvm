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

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.Flow;

import org.springframework.r2dbc.core.DatabaseClient;

import dev.daymor.ultimanexus.jvm.application.contract.account.FederatedLinks;
import dev.daymor.ultimanexus.jvm.application.contract.account.LinkedProvider;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * The federated links over R2DBC, for the reactive stack.
 *
 * <p>
 * The key is unique in the table, so two first sign-ins of one identity link it once: the second sees that nothing
 * was inserted.
 * </p>
 *
 * {@snippet :
 *
 * FederatedLinks links = new R2dbcFederatedLinks(DatabaseClient.create(connectionFactory), Clock.systemUTC());
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class R2dbcFederatedLinks implements FederatedLinks {

    /** The database client. */
    private final DatabaseClient client;

    /** The clock. */
    private final Clock clock;

    /**
     * Creates the store.
     *
     * @param client the database client.
     * @param clock  the clock.
     */
    public R2dbcFederatedLinks(final DatabaseClient client, final Clock clock) {

        this.client = Objects.requireNonNull(client, "client");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    @Override
    public Flow.Publisher<UUID> findAccount(final String key) {

        return ReactorFlow.toFlow(client.sql(AccountSql.LINKED_ACCOUNT)
            .bind(AccountSql.KEY, key)
            .map(row -> Objects.requireNonNull(row.get(AccountSql.ACCOUNT_ID, UUID.class)))
            .one());
    }

    @Override
    public Flow.Publisher<Boolean> link(final UUID accountId, final String provider, final String key) {

        return ReactorFlow.toFlow(client.sql(AccountSql.INSERT_LINK)
            .bind(AccountSql.ID, UUID.randomUUID())
            .bind(AccountSql.ACCOUNT, accountId)
            .bind(AccountSql.PROVIDER, provider)
            .bind(AccountSql.KEY, key)
            .bind(AccountSql.CREATED, AccountSql.toDatabase(clock.instant()))
            .fetch()
            .rowsUpdated()
            .map(inserted -> inserted > 0));
    }

    @Override
    public Flow.Publisher<List<String>> providersOf(final UUID accountId) {

        return ReactorFlow.toFlow(client.sql(AccountSql.PROVIDERS_OF)
            .bind(AccountSql.ACCOUNT, accountId)
            .map(row -> Objects.requireNonNull(row.get(AccountSql.PROVIDER, String.class)))
            .all()
            .collectList());
    }

    @Override
    public Flow.Publisher<List<LinkedProvider>> detailsOf(final UUID accountId) {

        return ReactorFlow.toFlow(client.sql(AccountSql.PROVIDER_DETAILS_OF)
            .bind(AccountSql.ACCOUNT, accountId)
            .map(row -> new LinkedProvider(Objects.requireNonNull(row.get(AccountSql.PROVIDER, String.class)),
                Objects.requireNonNull(row.get(AccountSql.FEDERATED_KEY, String.class)),
                Objects.requireNonNull(row.get(AccountSql.LINKED_AT, OffsetDateTime.class)).toInstant()))
            .all()
            .collectList());
    }

    @Override
    public Flow.Publisher<Boolean> unlink(final UUID accountId, final String provider) {

        return ReactorFlow.toFlow(client.sql(AccountSql.UNLINK)
            .bind(AccountSql.ACCOUNT, accountId)
            .bind(AccountSql.PROVIDER, provider)
            .fetch()
            .rowsUpdated()
            .map(removed -> removed > 0));
    }

    @Override
    public Flow.Publisher<Void> deleteAllOf(final UUID accountId) {

        return ReactorFlow.toFlow(client.sql(AccountSql.DELETE_LINKS_OF).bind(AccountSql.ACCOUNT, accountId).then());
    }
}
