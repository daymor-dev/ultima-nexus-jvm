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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.privacy.jpa;

import java.util.List;
import java.util.Objects;

import javax.sql.DataSource;

import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.boot.jdbc.init.DataSourceScriptDatabaseInitializer;
import org.springframework.boot.sql.init.DatabaseInitializationMode;
import org.springframework.boot.sql.init.DatabaseInitializationSettings;

/**
 * Provisions the per-subject key table at startup.
 *
 * <p>
 * The key table is framework-owned, so an application that marks a field
 * {@code encrypted} should not also have to hand-write a migration for it —
 * a crypto-shred that failed on its first write would leave the application
 * believing it had erased data it had not. The initializer runs an
 * idempotent {@code CREATE TABLE IF NOT EXISTS} at startup, after any
 * Flyway or Liquibase migration, so it composes with an application that
 * manages the rest of its schema with a migration tool.
 * </p>
 *
 * <p>
 * An application that prefers to own this table outright can create it in
 * its own migration: the script is idempotent, so an existing table is left
 * untouched.
 * </p>
 *
 * {@snippet :
 *
 * SubjectKeySchemaInitializer initializer = new SubjectKeySchemaInitializer(dataSource);
 * }
 *
 * @author Malcolm Rozé
 * @see    JdbcSubjectKeyStore
 * @since  0.9.0
 */
public class SubjectKeySchemaInitializer implements SmartInitializingSingleton {

    /** The classpath location of the idempotent key-table script. */
    private static final String SCHEMA_LOCATION
        = "classpath:dev/daymor/ultimanexus/jvm/infrastructure/spring/privacy/jpa/subject-key-schema.sql";

    /** The data source the table is provisioned on. */
    private final DataSource dataSource;

    /**
     * Creates an initializer provisioning the key table on the given data
     * source.
     *
     * @param dataSource the application's data source.
     */
    public SubjectKeySchemaInitializer(final DataSource dataSource) {

        this.dataSource = Objects.requireNonNull(dataSource, "dataSource");
    }

    /**
     * Applies the key-table script once every singleton exists.
     *
     * <p>
     * This is deliberately the only moment the script runs. Spring's
     * script initializers are wired to run before the persistence
     * provider builds its own schema, so an application left on a generating
     * {@code ddl-auto} would drop the key table moments after it was
     * created — and with it every subject's key, making all encrypted
     * values unreadable. Re-applying afterwards restores it.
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
        // ALWAYS, not the EMBEDDED default: subject keys are kept on a real database, so the default would skip the
        // script on every deployment that matters and leave the table absent with no error.
        settings.setMode(DatabaseInitializationMode.ALWAYS);
        return settings;
    }
}
