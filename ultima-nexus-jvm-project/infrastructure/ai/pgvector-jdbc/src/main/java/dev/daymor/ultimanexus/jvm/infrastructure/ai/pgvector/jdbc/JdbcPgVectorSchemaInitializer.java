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

package dev.daymor.ultimanexus.jvm.infrastructure.ai.pgvector.jdbc;

import java.util.Objects;

import javax.sql.DataSource;

import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;

import dev.daymor.ultimanexus.jvm.infrastructure.ai.pgvector.PgVectorSchema;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.pgvector.PgVectorSettings;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.pgvector.PgVectorSql;

/**
 * Provisions the pgvector extension, table and index at startup, over a
 * {@link DataSource}.
 *
 * <p>
 * Runs {@link PgVectorSchema#statements} once every singleton exists, then
 * verifies the extension is installed and fails startup with an actionable
 * message when it is not. The statements are idempotent, so a restart is
 * harmless.
 * </p>
 *
 * {@snippet :
 *
 * new JdbcPgVectorSchemaInitializer(dataSource, settings).afterSingletonsInstantiated();
 * }
 *
 * @author Malcolm Rozé
 * @see    PgVectorSchema
 * @since  0.9.0
 */
public class JdbcPgVectorSchemaInitializer implements SmartInitializingSingleton {

    /** The data source the schema is provisioned over. */
    private final DataSource dataSource;

    /** The table shape. */
    private final PgVectorSettings settings;

    /**
     * Creates an initializer over the application's data source.
     *
     * @param dataSource the application's data source.
     * @param settings   the table shape.
     */
    public JdbcPgVectorSchemaInitializer(final DataSource dataSource, final PgVectorSettings settings) {

        this.dataSource = Objects.requireNonNull(dataSource, "dataSource");
        this.settings = Objects.requireNonNull(settings, "settings");
    }

    /**
     * Runs the schema statements once every singleton exists.
     */
    @Override
    public void afterSingletonsInstantiated() {

        final JdbcTemplate template = new JdbcTemplate(dataSource);
        final String product = template
            .execute((ConnectionCallback<String>) connection -> connection.getMetaData().getDatabaseProductName());

        if (!"PostgreSQL".equals(product)) {

            throw new IllegalStateException(PgVectorSchema.unsupportedDatabaseMessage(String.valueOf(product)));
        }
        PgVectorSchema.statements(settings).forEach(template::execute);
        final Long count = template.queryForObject(PgVectorSql.EXTENSION_COUNT, Long.class);

        if (count == null || count == 0) {

            throw new IllegalStateException(PgVectorSchema.missingExtensionMessage(settings));
        }
    }
}
