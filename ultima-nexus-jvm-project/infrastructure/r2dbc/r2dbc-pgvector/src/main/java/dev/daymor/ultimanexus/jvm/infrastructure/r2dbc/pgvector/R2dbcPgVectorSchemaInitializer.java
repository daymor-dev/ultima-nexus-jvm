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

package dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.pgvector;

import java.util.Locale;
import java.util.Objects;

import io.r2dbc.spi.ConnectionFactory;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.r2dbc.core.DatabaseClient;
import reactor.core.publisher.Flux;

import dev.daymor.ultimanexus.jvm.infrastructure.ai.pgvector.PgVectorSchema;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.pgvector.PgVectorSettings;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.pgvector.PgVectorSql;
import dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.startup.StartupBlocking;

/**
 * Provisions the pgvector extension, table and index at startup, on a reactive
 * R2DBC connection.
 *
 * <p>
 * Runs {@link PgVectorSchema#statements} once every singleton exists: a
 * connection factory whose details are contributed late — by Docker Compose or
 * a Testcontainers service connection — is only then pointing at the real
 * database. The statements are idempotent, so a restart is harmless.
 * </p>
 *
 * {@snippet :
 *
 * new R2dbcPgVectorSchemaInitializer(connectionFactory, settings).afterSingletonsInstantiated();
 * }
 *
 * @author Malcolm Rozé
 * @see    PgVectorSchema
 * @since  0.9.0
 */
public class R2dbcPgVectorSchemaInitializer implements SmartInitializingSingleton {

    /** The connection factory the schema is provisioned over. */
    private final ConnectionFactory connectionFactory;

    /** The table shape. */
    private final PgVectorSettings settings;

    /** Bounds the wait on the database. */
    private final StartupBlocking startup;

    /**
     * Creates an initializer over the application's connection factory.
     *
     * @param connectionFactory the application's reactive connection factory.
     * @param settings          the table shape.
     */
    public R2dbcPgVectorSchemaInitializer(final ConnectionFactory connectionFactory, final PgVectorSettings settings) {

        this(connectionFactory, settings, StartupBlocking.defaults());
    }

    /**
     * Creates an initializer whose wait on the database is bounded by the given helper.
     *
     * @param connectionFactory the application's reactive connection factory.
     * @param settings          the table shape.
     * @param startup           bounds the wait on the database.
     */
    public R2dbcPgVectorSchemaInitializer(
        final ConnectionFactory connectionFactory, final PgVectorSettings settings, final StartupBlocking startup) {

        this.startup = Objects.requireNonNull(startup, "startup");
        this.connectionFactory = Objects.requireNonNull(connectionFactory, "connectionFactory");
        this.settings = Objects.requireNonNull(settings, "settings");
    }

    /**
     * Runs the schema statements once every singleton exists.
     */
    @Override
    public void afterSingletonsInstantiated() {

        final DatabaseClient client = DatabaseClient.create(connectionFactory);
        final String product = connectionFactory.getMetadata().getName();

        if (!product.toLowerCase(Locale.ROOT).contains("postgres")) {

            throw new IllegalStateException(PgVectorSchema.unsupportedDatabaseMessage(product));
        }
        final Long extensions = startup.await("the pgvector schema",
            Flux.fromIterable(PgVectorSchema.statements(settings))
                .concatMap(statement -> client.sql(statement).fetch().rowsUpdated())
                .then(client.sql(PgVectorSql.EXTENSION_COUNT).map(row -> row.get(0, Long.class)).one()));

        if (extensions == null || extensions <= 0) {

            throw new IllegalStateException(PgVectorSchema.missingExtensionMessage(settings));
        }
    }
}
