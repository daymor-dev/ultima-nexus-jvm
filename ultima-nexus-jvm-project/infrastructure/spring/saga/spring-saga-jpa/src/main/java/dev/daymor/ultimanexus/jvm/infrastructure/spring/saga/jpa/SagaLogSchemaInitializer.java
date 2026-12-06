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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.saga.jpa;

import java.util.List;
import java.util.Objects;

import javax.sql.DataSource;

import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.boot.jdbc.init.DataSourceScriptDatabaseInitializer;
import org.springframework.boot.sql.init.DatabaseInitializationMode;
import org.springframework.boot.sql.init.DatabaseInitializationSettings;

/**
 * Provisions the saga-log tables before any saga writes to them.
 *
 * <p>
 * The log is framework-owned, so an application that declares a saga
 * should not also have to hand-write a migration for it. A saga whose
 * first write failed would be worse than one that never started: the
 * coordinator would run steps in other services with no record of having
 * done so. The initializer runs an idempotent
 * {@code CREATE TABLE IF NOT EXISTS} at startup, after any Flyway or
 * Liquibase migration, so it composes with an application that manages
 * the rest of its schema with a migration tool.
 * </p>
 *
 * <p>
 * An application that prefers to own these tables can create them in its
 * own migration; the script leaves an existing definition untouched.
 * </p>
 *
 * {@snippet :
 *
 * SagaLogSchemaInitializer initializer = new SagaLogSchemaInitializer(dataSource);
 * }
 *
 * @author Malcolm Rozé
 * @see    JdbcSagaLog
 * @since  0.9.0
 */
public class SagaLogSchemaInitializer implements SmartInitializingSingleton {

    /** The classpath location of the idempotent saga-log script. */
    private static final String SCHEMA_LOCATION
        = "classpath:dev/daymor/ultimanexus/jvm/infrastructure/spring/saga/jpa/saga-log-schema.sql";

    /** The data source the table is provisioned on. */
    private final DataSource dataSource;

    /**
     * Creates an initializer provisioning the saga-log tables on the
     * given data source.
     *
     * @param dataSource the application's data source.
     */
    public SagaLogSchemaInitializer(final DataSource dataSource) {

        this.dataSource = Objects.requireNonNull(dataSource, "dataSource");
    }

    /**
     * Applies the saga-log script once every singleton exists.
     *
     * <p>
     * This is deliberately the only moment the script runs. Spring's
     * script initializers are wired to run before the persistence
     * provider builds its own schema, so an application left on a generating
     * {@code ddl-auto} would drop these tables moments after they were
     * created, and the first saga to run would have nowhere to record
     * itself. Waiting until the
     * context has finished starting sidesteps that, and also a data
     * source whose connection details are contributed late — by Docker
     * Compose or a Testcontainers service connection — which is not yet
     * pointing at the real database any earlier.
     * </p>
     */
    @Override
    public void afterSingletonsInstantiated() {

        new DataSourceScriptDatabaseInitializer(dataSource, settings()).initializeDatabase();
    }

    /**
     * Returns the settings running the saga-log script on every
     * database.
     *
     * @return the initialization settings, never {@code null}.
     */
    private static DatabaseInitializationSettings settings() {

        final DatabaseInitializationSettings settings = new DatabaseInitializationSettings();
        settings.setSchemaLocations(List.of(SCHEMA_LOCATION));
        settings.setContinueOnError(false);
        // ALWAYS, not the EMBEDDED default: sagas are coordinated against a real database, so the default would skip
        // the script on every deployment that matters and leave the tables absent with no error.
        settings.setMode(DatabaseInitializationMode.ALWAYS);
        return settings;
    }
}
