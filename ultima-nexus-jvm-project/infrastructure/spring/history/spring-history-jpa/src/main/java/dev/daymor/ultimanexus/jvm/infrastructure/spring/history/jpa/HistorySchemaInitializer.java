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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.history.jpa;

import java.util.List;
import java.util.Objects;

import javax.sql.DataSource;

import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.boot.jdbc.init.DataSourceScriptDatabaseInitializer;
import org.springframework.boot.sql.init.DatabaseInitializationMode;
import org.springframework.boot.sql.init.DatabaseInitializationSettings;

/**
 * Provisions the shared audit-trail table before anything writes to it.
 *
 * <p>
 * The trail table is framework-owned, so an application that adds
 * {@code @History} to an entity should not also have to hand-write a
 * migration for it — an audit trail that silently fails on its first
 * write would be worse than no audit trail at all. The initializer runs
 * an idempotent {@code CREATE TABLE IF NOT EXISTS} once the context has
 * finished starting — after any Flyway or Liquibase migration and after
 * the persistence provider has built its own schema — so it composes with
 * an application that manages the rest of its schema either way.
 * </p>
 *
 * <p>
 * An application that prefers to own this table outright can declare its
 * own initializer bean, or simply create the table in its own migration:
 * the script is idempotent, so an existing table is left untouched.
 * </p>
 *
 * {@snippet :
 *
 * HistorySchemaInitializer initializer = new HistorySchemaInitializer(dataSource);
 * }
 *
 * @author Malcolm Rozé
 * @see    JdbcHistoryStore
 * @since  0.9.0
 */
public class HistorySchemaInitializer implements SmartInitializingSingleton {

    /** The classpath location of the idempotent trail-table script. */
    private static final String SCHEMA_LOCATION
        = "classpath:dev/daymor/ultimanexus/jvm/infrastructure/spring/history/jpa/entity-history-schema.sql";

    /** The data source the trail table is provisioned on. */
    private final DataSource dataSource;

    /**
     * Creates an initializer provisioning the trail table on the given
     * data source.
     *
     * @param dataSource the application's data source.
     */
    public HistorySchemaInitializer(final DataSource dataSource) {

        this.dataSource = Objects.requireNonNull(dataSource, "dataSource");
    }

    /**
     * Applies the trail-table script once every singleton exists.
     *
     * <p>
     * This is deliberately the only moment the script runs. Spring's
     * script initializers are wired to run before the persistence
     * provider builds its schema, which would be too early twice over:
     * an application left on a generating {@code ddl-auto} would drop the
     * trail table moments after it was created, and a data source whose
     * connection details are contributed late — by Docker Compose or a
     * Testcontainers service connection — is not yet pointing at the real
     * database that early. Waiting until the context has finished
     * starting sidesteps both, and costs nothing: the trail is only ever
     * touched when an entity changes, which cannot happen before the
     * application is serving.
     * </p>
     */
    @Override
    public void afterSingletonsInstantiated() {

        new DataSourceScriptDatabaseInitializer(dataSource, settings()).initializeDatabase();
    }

    private static DatabaseInitializationSettings settings() {

        final DatabaseInitializationSettings settings = new DatabaseInitializationSettings();
        settings.setSchemaLocations(List.of(SCHEMA_LOCATION));
        settings.setContinueOnError(false);
        // ALWAYS, not the EMBEDDED default: an audit trail is kept on a real database, so the default would skip
        // the script on every deployment that matters and leave the table absent with no error.
        settings.setMode(DatabaseInitializationMode.ALWAYS);
        return settings;
    }
}
