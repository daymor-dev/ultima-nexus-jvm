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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.tenancy.reactive;

import io.r2dbc.spi.Connection;
import io.r2dbc.spi.ConnectionFactories;
import io.r2dbc.spi.ConnectionFactory;
import io.r2dbc.spi.ConnectionFactoryOptions;
import io.r2dbc.spi.Result;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.testcontainers.postgresql.PostgreSQLContainer;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantPropagation;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidTenantException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Integration test proving {@link TenantSchemaConnectionFactory} routes each tenant to its own schema of a live
 * PostgreSQL through one physical connection, so the connection that served one tenant is the very one the next
 * checkout gets and must never carry the previous schema along.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class TenantSchemaConnectionFactoryIT {

    /** The schema a connection rests on. */
    private static final String DEFAULT_SCHEMA = "public";

    /** What the first tenant's memo says. */
    private static final String ACME_MEMO = "acme memo";

    /** What the second tenant's memo says. */
    private static final String GLOBEX_MEMO = "globex memo";

    /** The statement reading a tenant's memo. */
    private static final String SELECT_MEMO = "SELECT text FROM memo WHERE id = 1";

    /** The tenant owning the first schema. */
    private static final String ACME = "acme";

    /** The tenant owning the second schema. */
    private static final String GLOBEX = "globex";

    /** PostgreSQL container shared across the test methods. */
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18-alpine");

    /** The one physical connection every checkout shares. */
    private static OneConnectionFactory pool;

    /** The factory under test. */
    private static TenantSchemaConnectionFactory routed;

    @BeforeAll
    static void start() {

        POSTGRES.start();
        final ConnectionFactory physical = ConnectionFactories.get(ConnectionFactoryOptions.builder()
            .option(ConnectionFactoryOptions.DRIVER, "postgresql")
            .option(ConnectionFactoryOptions.HOST, POSTGRES.getHost())
            .option(ConnectionFactoryOptions.PORT, POSTGRES.getMappedPort(PostgreSQLContainer.POSTGRESQL_PORT))
            .option(ConnectionFactoryOptions.USER, POSTGRES.getUsername())
            .option(ConnectionFactoryOptions.PASSWORD, POSTGRES.getPassword())
            .option(ConnectionFactoryOptions.DATABASE, POSTGRES.getDatabaseName())
            .build());
        pool = new OneConnectionFactory(physical);
        routed = TenantSchemaConnectionFactory.of(pool, () -> null, DEFAULT_SCHEMA);

        Flux.just("CREATE SCHEMA acme", "CREATE SCHEMA globex",
            "CREATE TABLE acme.memo (id integer PRIMARY KEY, text text NOT NULL)",
            "CREATE TABLE globex.memo (id integer PRIMARY KEY, text text NOT NULL)",
            "INSERT INTO acme.memo VALUES (1, 'acme memo')", "INSERT INTO globex.memo VALUES (1, 'globex memo')")
            .concatMap(sql -> Mono.usingWhen(pool.create(),
                connection -> Flux.from(connection.createStatement(sql).execute())
                    .flatMap(Result::getRowsUpdated)
                    .then(),
                connection -> Mono.empty()))
            .blockLast();
    }

    @AfterAll
    static void stop() {

        pool.closePhysical();
        POSTGRES.stop();
    }

    @Test
    void shouldReadOwnRowOfTheSameIdThroughOneConnectionForEachTenant() {

        assertThat(textOfMemoOne(ACME)).isEqualTo(ACME_MEMO);
        assertThat(textOfMemoOne(GLOBEX)).isEqualTo(GLOBEX_MEMO);
        assertThat(textOfMemoOne(ACME)).isEqualTo(ACME_MEMO);
    }

    @Test
    void shouldPutSchemaBackWhenConnectionIsReturned() {

        textOfMemoOne(ACME);

        final String schema
            = Mono
                .usingWhen(routed.create(),
                    connection -> Flux.from(connection.createStatement("SELECT current_schema()").execute())
                        .flatMap(result -> result.map((row, metadata) -> row.get(0, String.class)))
                        .next(),
                    Connection::close)
                .block();

        assertThat(schema).isEqualTo(DEFAULT_SCHEMA);
    }

    @Test
    void shouldNeverReachSharedSchemaForHostileTenant() {

        for (final String hostile: new String[] {
            DEFAULT_SCHEMA, "pg_catalog", "acme; DROP SCHEMA acme CASCADE", "ACME"
        }) {

            final Mono<? extends Connection> create = Mono.from(routed.create())
                .contextWrite(context -> context.put(TenantPropagation.CONTEXT_KEY, hostile));

            assertThatThrownBy(create::block).isInstanceOf(InvalidTenantException.class);
        }
    }

    private static String textOfMemoOne(final String tenant) {

        return Mono
            .usingWhen(routed.create(),
                connection -> Flux.from(connection.createStatement(SELECT_MEMO).execute())
                    .flatMap(result -> result.map((row, metadata) -> row.get(0, String.class)))
                    .next(),
                Connection::close)
            .contextWrite(context -> context.put(TenantPropagation.CONTEXT_KEY, tenant))
            .block();
    }
}
