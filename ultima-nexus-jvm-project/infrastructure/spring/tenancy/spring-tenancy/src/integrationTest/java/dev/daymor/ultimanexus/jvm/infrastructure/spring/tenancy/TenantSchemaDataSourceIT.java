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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.tenancy;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.postgresql.ds.PGSimpleDataSource;
import org.testcontainers.postgresql.PostgreSQLContainer;

import dev.daymor.ultimanexus.jvm.application.exception.InvalidTenantException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Integration test proving {@link TenantSchemaDataSource} routes each tenant to its own schema of a live
 * PostgreSQL through a pool of one connection, so a connection that served one tenant is the very connection the next
 * checkout gets and must never carry the previous schema along.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class TenantSchemaDataSourceIT {

    /** The schema a connection rests on. */
    private static final String DEFAULT_SCHEMA = "public";

    /** The failure of a read that finds no row. */
    private static final String NO_ROW = "The memo is missing";

    /** The statement creating a tenant's schema. */
    private static final String CREATE_SCHEMA = "CREATE SCHEMA ";

    /** The statement filling a tenant's memo table. */
    private static final String INSERT_MEMO = "INSERT INTO %s.memo VALUES (1, '%s')";

    /** What the first tenant's memo says. */
    private static final String ACME_MEMO = "acme memo";

    /** What the second tenant's memo says. */
    private static final String GLOBEX_MEMO = "globex memo";

    /** The tenant owning the first schema. */
    private static final String ACME = "acme";

    /** The tenant owning the second schema. */
    private static final String GLOBEX = "globex";

    /** The table both tenants hold, named the same in each schema. */
    private static final String CREATE_TABLE = "CREATE TABLE %s.memo (id integer PRIMARY KEY, text text NOT NULL)";

    /** PostgreSQL container shared across the test methods. */
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18-alpine");

    /** The tenant bound for the running test. */
    private static final AtomicReference<String> BOUND = new AtomicReference<>();

    /** The pool of one physical connection the routing data source wraps. */
    private static OneConnectionPool pool;

    /** The data source under test. */
    private static TenantSchemaDataSource routed;

    @BeforeAll
    static void start() throws SQLException {

        POSTGRES.start();
        final PGSimpleDataSource physical = new PGSimpleDataSource();
        physical.setUrl(POSTGRES.getJdbcUrl());
        physical.setUser(POSTGRES.getUsername());
        physical.setPassword(POSTGRES.getPassword());
        pool = new OneConnectionPool(physical.getConnection());
        routed = new TenantSchemaDataSource(pool, BOUND::get, DEFAULT_SCHEMA);

        try (Statement statement = pool.physical().createStatement()) {

            statement.execute(CREATE_SCHEMA + ACME);
            statement.execute(CREATE_SCHEMA + GLOBEX);
            statement.execute(CREATE_TABLE.formatted(ACME));
            statement.execute(CREATE_TABLE.formatted(GLOBEX));
            statement.execute(INSERT_MEMO.formatted(ACME, ACME_MEMO));
            statement.execute(INSERT_MEMO.formatted(GLOBEX, GLOBEX_MEMO));
        }
    }

    @AfterAll
    static void stop() throws SQLException {

        pool.physical().close();
        POSTGRES.stop();
    }

    @Test
    void shouldReadOwnRowOfTheSameIdThroughOneConnectionForEachTenant() throws SQLException {

        assertThat(textOfMemoOne(ACME)).isEqualTo(ACME_MEMO);
        assertThat(textOfMemoOne(GLOBEX)).isEqualTo(GLOBEX_MEMO);
        assertThat(textOfMemoOne(ACME)).isEqualTo(ACME_MEMO);
    }

    @Test
    void shouldPutSchemaBackWhenConnectionIsReturned() throws SQLException {

        textOfMemoOne(ACME);

        BOUND.set(null);

        try (Connection connection = routed.getConnection()) {

            assertThat(connection.getSchema()).isEqualTo(DEFAULT_SCHEMA);
        }
        assertThat(pool.physical().getSchema()).isEqualTo(DEFAULT_SCHEMA);
    }

    @Test
    void shouldFailClosedForTenantWithoutSchemaInsteadOfReadingSharedData() {

        BOUND.set("unknown_tenant");

        assertThatThrownBy(() -> {

            try (Connection connection = routed.getConnection(); Statement statement = connection.createStatement()) {

                statement.executeQuery("SELECT text FROM memo");
            }
        }).isInstanceOf(SQLException.class);
        BOUND.set(null);
    }

    @Test
    void shouldNeverReachSharedSchemaForHostileTenant() {

        BOUND.set(DEFAULT_SCHEMA);
        assertThatThrownBy(routed::getConnection).isInstanceOf(InvalidTenantException.class);
        BOUND.set("pg_catalog");
        assertThatThrownBy(routed::getConnection).isInstanceOf(InvalidTenantException.class);
        BOUND.set("acme; DROP SCHEMA acme CASCADE");
        assertThatThrownBy(routed::getConnection).isInstanceOf(InvalidTenantException.class);
        BOUND.set(null);
        assertThat(pool.checkedOut()).isFalse();
    }

    private static String textOfMemoOne(final String tenant) throws SQLException {

        BOUND.set(tenant);

        try (Connection connection = routed.getConnection(); Statement statement = connection.createStatement();
            ResultSet rows = statement.executeQuery("SELECT text FROM memo WHERE id = 1")) {

            if (!rows.next()) {

                throw new SQLException(NO_ROW);
            }
            return rows.getString(1);
        } finally {

            BOUND.set(null);
        }
    }
}
