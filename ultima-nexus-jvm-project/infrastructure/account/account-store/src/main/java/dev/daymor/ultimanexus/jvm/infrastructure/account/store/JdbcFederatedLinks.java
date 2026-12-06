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

import org.springframework.jdbc.core.simple.JdbcClient;

import dev.daymor.ultimanexus.jvm.application.contract.account.FederatedLinks;
import dev.daymor.ultimanexus.jvm.application.contract.account.LinkedProvider;

/**
 * The federated links over JDBC, for the servlet stack.
 *
 * <p>
 * The key is unique in the table, so two first sign-ins of one identity link it once: the second sees that nothing
 * was inserted.
 * </p>
 *
 * {@snippet :
 *
 * FederatedLinks links = new JdbcFederatedLinks(JdbcClient.create(dataSource), Clock.systemUTC());
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class JdbcFederatedLinks implements FederatedLinks {

    /** The JDBC client. */
    private final JdbcClient client;

    /** The clock. */
    private final Clock clock;

    /**
     * Creates the store.
     *
     * @param client the JDBC client.
     * @param clock  the clock.
     */
    public JdbcFederatedLinks(final JdbcClient client, final Clock clock) {

        this.client = Objects.requireNonNull(client, "client");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    @Override
    public Flow.Publisher<UUID> findAccount(final String key) {

        return BlockingPublishers.call(() -> client.sql(AccountSql.LINKED_ACCOUNT)
            .param(AccountSql.KEY, key)
            .query(UUID.class)
            .optional()
            .orElse(null));
    }

    @Override
    public Flow.Publisher<Boolean> link(final UUID accountId, final String provider, final String key) {

        return BlockingPublishers.call(() -> client.sql(AccountSql.INSERT_LINK)
            .param(AccountSql.ID, UUID.randomUUID())
            .param(AccountSql.ACCOUNT, accountId)
            .param(AccountSql.PROVIDER, provider)
            .param(AccountSql.KEY, key)
            .param(AccountSql.CREATED, AccountSql.toDatabase(clock.instant()))
            .update()
            > 0);
    }

    @Override
    public Flow.Publisher<List<String>> providersOf(final UUID accountId) {

        return BlockingPublishers.call(
            () -> client.sql(AccountSql.PROVIDERS_OF).param(AccountSql.ACCOUNT, accountId).query(String.class).list());
    }

    @Override
    public Flow.Publisher<List<LinkedProvider>> detailsOf(final UUID accountId) {

        return BlockingPublishers.call(() -> client.sql(AccountSql.PROVIDER_DETAILS_OF)
            .param(AccountSql.ACCOUNT, accountId)
            .query((rs, index) -> new LinkedProvider(rs.getString(AccountSql.PROVIDER),
                rs.getString(AccountSql.FEDERATED_KEY),
                rs.getObject(AccountSql.LINKED_AT, OffsetDateTime.class).toInstant()))
            .list());
    }

    @Override
    public Flow.Publisher<Boolean> unlink(final UUID accountId, final String provider) {

        return BlockingPublishers.call(() -> client.sql(AccountSql.UNLINK)
            .param(AccountSql.ACCOUNT, accountId)
            .param(AccountSql.PROVIDER, provider)
            .update()
            > 0);
    }

    @Override
    public Flow.Publisher<Void> deleteAllOf(final UUID accountId) {

        return BlockingPublishers
            .run(() -> client.sql(AccountSql.DELETE_LINKS_OF).param(AccountSql.ACCOUNT, accountId).update());
    }
}
