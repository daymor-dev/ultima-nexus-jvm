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

import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

import javax.sql.DataSource;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.configuration.FluentConfiguration;
import org.jspecify.annotations.Nullable;

/**
 * Creates a tenant's schema and runs the application's Flyway migrations in it.
 *
 * <p>
 * Flyway takes the first schema it is given as the schema it works in: it creates it when missing, keeps its
 * schema history table there and sets the search path while it migrates, so every tenant has its own history and
 * versions. The data source it migrates through must not be routed by tenant, because Flyway selects the schema
 * itself; pass the pool behind the routing data source.
 * </p>
 *
 * {@snippet :
 *
 * Consumer<String> applier = new FlywayTenantSchemaApplier(pool, List.of("classpath:db/migration"), false);
 *
 * applier.accept("acme");
 * }
 *
 * @author Malcolm Rozé
 * @see    CachingTenantSchemaProvisioner
 * @since  0.9.0
 */
public final class FlywayTenantSchemaApplier implements Consumer<String> {

    /** Points a Flyway configuration at the database: the pool behind the routing data source, or a URL. */
    private final Consumer<FluentConfiguration> database;

    /** The migration locations the application's own Flyway run reads. */
    private final List<String> locations;

    /** Whether a schema that holds tables but no history is baselined. */
    private final boolean baselineOnMigrate;

    /**
     * Creates the applier.
     *
     * @param pool              the pool behind the routing data source, not routed by tenant.
     * @param locations         the migration locations of the application's own Flyway run.
     * @param baselineOnMigrate whether Flyway baselines a schema that holds tables but no history.
     */
    public FlywayTenantSchemaApplier(
        final DataSource pool, final List<String> locations, final boolean baselineOnMigrate) {

        this(configuration -> configuration.dataSource(Objects.requireNonNull(pool, "pool")), locations,
            baselineOnMigrate);
    }

    /**
     * Creates the applier for an application that has no JDBC data source, such as a reactive one migrating through
     * the JDBC URL Flyway is given.
     *
     * @param url               the JDBC URL of the database.
     * @param user              the database user, {@code null} when the URL carries it.
     * @param password          the database password, {@code null} when the URL carries it.
     * @param locations         the migration locations of the application's own Flyway run.
     * @param baselineOnMigrate whether Flyway baselines a schema that holds tables but no history.
     */
    public FlywayTenantSchemaApplier(
        final String url, final @Nullable String user, final @Nullable String password, final List<String> locations,
        final boolean baselineOnMigrate) {

        this(configuration -> configuration.dataSource(Objects.requireNonNull(url, "url"), user, password), locations,
            baselineOnMigrate);
    }

    private FlywayTenantSchemaApplier(
        final Consumer<FluentConfiguration> database, final List<String> locations, final boolean baselineOnMigrate) {

        this.database = database;
        this.locations = List.copyOf(locations);
        this.baselineOnMigrate = baselineOnMigrate;
    }

    @Override
    public void accept(final String schema) {

        final FluentConfiguration configuration = Flyway.configure();
        database.accept(configuration);
        configuration.locations(locations.toArray(String[]::new))
            .schemas(schema)
            .createSchemas(true)
            .baselineOnMigrate(baselineOnMigrate)
            .load()
            .migrate();
    }
}
