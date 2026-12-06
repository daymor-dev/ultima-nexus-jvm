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
import java.util.List;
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
 * Integration test proving {@link FlywayTenantSchemaApplier}, behind a {@link CachingTenantSchemaProvisioner},
 * gives each tenant a schema of its own with the migrated tables, through the routed {@link TenantSchemaDataSource}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FlywayTenantSchemaApplierIT {

    /** The schema every connection rests on. */
    private static final String DEFAULT_SCHEMA = "public";

    /** One tenant. */
    private static final String ACME = "acme";

    /** The other tenant. */
    private static final String GLOBEX = "globex";

    /** What the first tenant's memo says. */
    private static final String ACME_MEMO = "acme memo";

    /** What the second tenant's memo says. */
    private static final String GLOBEX_MEMO = "globex memo";

    /** The failure of a read that finds no row. */
    private static final String NO_ROW = "The query returned no row";

    /** PostgreSQL container shared across the test methods. */
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18-alpine");

    /** The tenant bound for the running test. */
    private static final AtomicReference<String> BOUND = new AtomicReference<>();

    /** The pool the migrations and the routed data source share. */
    private static PGSimpleDataSource pool;

    /** The provisioner under test. */
    private static CachingTenantSchemaProvisioner provisioner;

    @BeforeAll
    static void start() {

        POSTGRES.start();
        pool = new PGSimpleDataSource();
        pool.setUrl(POSTGRES.getJdbcUrl());
        pool.setUser(POSTGRES.getUsername());
        pool.setPassword(POSTGRES.getPassword());
        provisioner = new CachingTenantSchemaProvisioner(DEFAULT_SCHEMA,
            new FlywayTenantSchemaApplier(pool, List.of("classpath:db/tenant-schema"), false));
    }

    @AfterAll
    static void stop() {

        POSTGRES.stop();
    }

    @Test
    void shouldGiveEachTenantItsOwnSchemaWithMigratedTablesAndOwnHistory() throws SQLException {

        provisioner.provision(ACME);
        provisioner.provision(GLOBEX);
        provisioner.provision(ACME);
        final TenantSchemaDataSource routed = new TenantSchemaDataSource(pool, BOUND::get, DEFAULT_SCHEMA);

        write(routed, ACME, ACME_MEMO);
        write(routed, GLOBEX, GLOBEX_MEMO);

        assertThat(read(routed, ACME)).isEqualTo(ACME_MEMO);
        assertThat(read(routed, GLOBEX)).isEqualTo(GLOBEX_MEMO);
        assertThat(count(pool, "SELECT count(*) FROM information_schema.tables WHERE table_schema = 'acme' "
            + "AND table_name = 'flyway_schema_history'")).isEqualTo(1);
        assertThat(count(pool, "SELECT count(*) FROM information_schema.tables WHERE table_schema = 'public' "
            + "AND table_name = 'memo'")).isZero();
    }

    @Test
    void shouldCreateNoSchemaForHostileTenant() throws SQLException {

        assertThatThrownBy(() -> provisioner.provision(DEFAULT_SCHEMA)).isInstanceOf(InvalidTenantException.class);
        assertThatThrownBy(() -> provisioner.provision("x\"; DROP SCHEMA acme CASCADE; --"))
            .isInstanceOf(InvalidTenantException.class);
        assertThat(count(pool, "SELECT count(*) FROM information_schema.schemata WHERE schema_name LIKE 'x%'"))
            .isZero();
    }

    private static void write(final TenantSchemaDataSource routed, final String tenant, final String text)
        throws SQLException {

        BOUND.set(tenant);

        try (Connection connection = routed.getConnection(); Statement statement = connection.createStatement()) {

            statement.executeUpdate("INSERT INTO memo VALUES (1, '" + text + "')");
        } finally {

            BOUND.set(null);
        }
    }

    private static String read(final TenantSchemaDataSource routed, final String tenant) throws SQLException {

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

    private static int count(final PGSimpleDataSource source, final String sql) throws SQLException {

        try (Connection connection = source.getConnection(); Statement statement = connection.createStatement();
            ResultSet rows = statement.executeQuery(sql)) {

            if (!rows.next()) {

                throw new SQLException(NO_ROW);
            }
            return rows.getInt(1);
        }
    }
}
