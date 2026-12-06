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
import java.time.Duration;
import java.time.ZoneOffset;
import java.util.stream.Stream;

import javax.sql.DataSource;

import io.r2dbc.spi.ConnectionFactories;
import io.r2dbc.spi.ConnectionFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.r2dbc.connection.R2dbcTransactionManager;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.transaction.reactive.TransactionalOperator;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.postgresql.PostgreSQLContainer;

import dev.daymor.ultimanexus.jvm.application.contract.account.AccountDirectory;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ExpiryPolicies;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduledTaskPort;
import dev.daymor.ultimanexus.jvm.infrastructure.account.AccountTransaction;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * The PostgreSQL database of the account store integration tests, started once for the test JVM, with a blocking and
 * a reactive stack over it.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class StoreDatabase {

    /** The name of the blocking stack in the reports. */
    static final String JDBC = "jdbc";

    /** The name of the reactive stack in the reports. */
    static final String R2DBC = "r2dbc";

    /** Names the factory the parameterized tests take their stacks from. */
    static final String STACK_SOURCE = "dev.daymor.ultimanexus.jvm.infrastructure.account.store.StoreDatabase#stacks";

    /** Names the factory the hand-off tests take their stacks from. */
    static final String HANDOFF_SOURCE
        = "dev.daymor.ultimanexus.jvm.infrastructure.account.store.StoreDatabase#handoffStacks";

    /** Resets the database between tests. */
    private static final String WIPE = "DROP SCHEMA public CASCADE; CREATE SCHEMA public;";

    /** PostgreSQL container shared by every test class; the test JVM's end stops it. */
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:alpine");

    /** The data source of the blocking stores. */
    private static final DataSource DATA_SOURCE;

    /** The connection factory of the reactive stores. */
    private static final ConnectionFactory CONNECTIONS;

    static {

        POSTGRES.start();
        DATA_SOURCE
            = new DriverManagerDataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
        CONNECTIONS = ConnectionFactories.get("r2dbc:postgresql://"
            + POSTGRES.getUsername()
            + ":"
            + POSTGRES.getPassword()
            + "@"
            + POSTGRES.getHost()
            + ":"
            + POSTGRES.getFirstMappedPort()
            + "/"
            + POSTGRES.getDatabaseName());
    }

    private StoreDatabase() {

        // Not instantiable
    }

    static void drop() {

        template().execute(WIPE);
    }

    static void reset() {

        drop();
        template().execute(AccountStoreSchema.script());
    }

    static JdbcTemplate template() {

        return new JdbcTemplate(DATA_SOURCE);
    }

    static AccountTransaction transaction(final Stores stores) {

        if (JDBC.equals(stores.name())) {

            final TransactionTemplate template = new TransactionTemplate(new DataSourceTransactionManager(DATA_SOURCE));

            return AccountTransaction.blocking(work -> template.executeWithoutResult(status -> work.run()));
        }
        final TransactionalOperator operator = TransactionalOperator.create(new R2dbcTransactionManager(CONNECTIONS));

        return work -> ReactorFlow.toFlow(operator.transactional(ReactorFlow.toMono(work)));
    }

    static Stores withLockTimeout(final Stores stores, final Duration lockTimeout) {

        final Clock clock = Clock.systemUTC();
        final AccountDirectory directory;

        if (JDBC.equals(stores.name())) {

            directory = new JdbcAccountDirectory(JdbcClient.create(DATA_SOURCE),
                new TransactionTemplate(new DataSourceTransactionManager(DATA_SOURCE)), clock, lockTimeout);
        } else {

            directory = new R2dbcAccountDirectory(DatabaseClient.create(CONNECTIONS),
                TransactionalOperator.create(new R2dbcTransactionManager(CONNECTIONS)), clock, lockTimeout);
        }
        return new Stores(stores.name(), directory, stores.states(), stores.sessions(), stores.tokens(),
            stores.oneTimeTokens(), stores.links());
    }

    static DataSource dataSource() {

        return DATA_SOURCE;
    }

    static Stream<Stores> stacks() {

        final JdbcClient client = JdbcClient.create(DATA_SOURCE);
        final DatabaseClient reactive = DatabaseClient.create(CONNECTIONS);
        final Clock clock = Clock.systemUTC();
        final TransactionTemplate blocking = new TransactionTemplate(new DataSourceTransactionManager(DATA_SOURCE));
        final TransactionalOperator operator = TransactionalOperator.create(new R2dbcTransactionManager(CONNECTIONS));

        return Stream.of(
            new Stores(JDBC, new JdbcAccountDirectory(client, blocking, clock), new JdbcSignInStates(client),
                new JdbcSignInSessions(client), new JdbcRefreshTokens(client), new JdbcOneTimeTokens(client),
                new JdbcFederatedLinks(client, clock)),
            new Stores(R2DBC, new R2dbcAccountDirectory(reactive, operator, clock), new R2dbcSignInStates(reactive),
                new R2dbcSignInSessions(reactive), new R2dbcRefreshTokens(reactive), new R2dbcOneTimeTokens(reactive),
                new R2dbcFederatedLinks(reactive, clock)));
    }

    static Stream<HandoffStack> handoffStacks() {

        final Clock clock = Clock.fixed(HandoffStack.NOW, ZoneOffset.UTC);
        final JdbcFederatedHandoffStore blocking = new JdbcFederatedHandoffStore(JdbcClient.create(DATA_SOURCE), clock);
        final R2dbcFederatedHandoffStore reactive
            = new R2dbcFederatedHandoffStore(DatabaseClient.create(CONNECTIONS), clock);

        return Stream.of(new HandoffStack(JDBC, blocking::save, blocking::take),
            new HandoffStack(R2DBC, (hash, handoff) -> StoreItSupport.await(reactive.save(hash, handoff)),
                hash -> StoreItSupport.await(reactive.take(hash))));
    }

    static void registerRetention(
        final Stores stores, final ScheduledTaskPort port, final Clock clock, final ExpiryPolicies policies) {

        if (JDBC.equals(stores.name())) {

            JdbcAccountRetention.register(port, JdbcClient.create(DATA_SOURCE), clock, policies);
        } else {

            R2dbcAccountRetention.register(port, DatabaseClient.create(CONNECTIONS), clock, policies);
        }
    }
}
