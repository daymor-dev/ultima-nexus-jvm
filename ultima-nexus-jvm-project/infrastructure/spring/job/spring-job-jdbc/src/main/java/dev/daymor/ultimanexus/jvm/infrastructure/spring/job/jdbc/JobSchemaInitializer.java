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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.job.jdbc;

import java.util.List;
import java.util.Objects;

import javax.sql.DataSource;

import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.boot.jdbc.init.DataSourceScriptDatabaseInitializer;
import org.springframework.boot.sql.init.DatabaseInitializationMode;
import org.springframework.boot.sql.init.DatabaseInitializationSettings;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.job.JobSchemaScript;

/**
 * Provisions the background-job table at startup over a data source.
 *
 * <p>
 * The script is idempotent, so an application that already manages the table
 * through its own migrations keeps that definition and this initializer
 * becomes a no-op.
 * </p>
 *
 * {@snippet :
 *
 * new JobSchemaInitializer(dataSource).afterSingletonsInstantiated();
 * }
 *
 * @author Malcolm Rozé
 * @see    JdbcJobStore
 * @since  0.9.0
 */
public class JobSchemaInitializer implements SmartInitializingSingleton {

    /** The data source the table is provisioned in. */
    private final DataSource dataSource;

    /**
     * Creates an initializer over the application's data source.
     *
     * @param dataSource the data source the table is provisioned in.
     */
    public JobSchemaInitializer(final DataSource dataSource) {

        this.dataSource = Objects.requireNonNull(dataSource, "dataSource");
    }

    /**
     * Runs the schema script once the container's singletons exist.
     */
    @Override
    public void afterSingletonsInstantiated() {

        new DataSourceScriptDatabaseInitializer(dataSource, settings()).initializeDatabase();
    }

    private static DatabaseInitializationSettings settings() {

        final DatabaseInitializationSettings settings = new DatabaseInitializationSettings();
        settings.setSchemaLocations(List.of(JobSchemaScript.LOCATION));
        settings.setContinueOnError(false);
        // ALWAYS, not the EMBEDDED default: the queue lives on a real database, so the default would skip the script
        // on every deployment that matters and leave the table absent.
        settings.setMode(DatabaseInitializationMode.ALWAYS);
        return settings;
    }
}
