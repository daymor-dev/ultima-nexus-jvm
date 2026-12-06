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

package dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.history;

import java.util.Objects;

import io.r2dbc.spi.ConnectionFactory;
import org.springframework.beans.factory.SmartInitializingSingleton;

import dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.startup.StartupBlocking;

/**
 * Provisions the shared audit-trail table before anything writes to it, on
 * a reactive R2DBC connection.
 *
 * <p>
 * The reactive peer of {@code HistorySchemaInitializer}. The trail table is
 * framework-owned, so an application that adds {@code @History} to a
 * reactive entity should not also have to hand-write a migration for it.
 * The initializer runs an idempotent {@code CREATE TABLE IF NOT EXISTS}
 * over the application's {@link ConnectionFactory} once the context has
 * finished starting, so it composes with an application that manages the
 * rest of its schema with a migration tool.
 * </p>
 *
 * <p>
 * An application that prefers to own this table outright can declare its own
 * initializer bean, or create the table in its own migration: the script is
 * idempotent, so an existing table is left untouched.
 * </p>
 *
 * {@snippet :
 *
 * ReactiveHistorySchemaInitializer initializer = new ReactiveHistorySchemaInitializer(connectionFactory);
 * }
 *
 * @author Malcolm Rozé
 * @see    R2dbcHistoryStore
 * @since  0.9.0
 */
public class ReactiveHistorySchemaInitializer implements SmartInitializingSingleton {

    /** The classpath location of the idempotent trail-table script. */
    private static final String SCHEMA_LOCATION
        = "classpath:dev/daymor/ultimanexus/jvm/infrastructure/r2dbc/history/entity-history-schema.sql";

    /** The connection factory the trail table is provisioned over. */
    private final ConnectionFactory connectionFactory;

    /** Bounds the wait on the database. */
    private final StartupBlocking startup;

    /**
     * Creates an initializer provisioning the trail table over the given
     * connection factory.
     *
     * @param connectionFactory the application's reactive connection
     *                          factory.
     */
    public ReactiveHistorySchemaInitializer(final ConnectionFactory connectionFactory) {

        this(connectionFactory, StartupBlocking.defaults());
    }

    /**
     * Creates an initializer whose wait on the database is bounded by the given helper.
     *
     * @param connectionFactory the application's reactive connection factory.
     * @param startup           bounds the wait on the database.
     */
    public ReactiveHistorySchemaInitializer(final ConnectionFactory connectionFactory, final StartupBlocking startup) {

        this.connectionFactory = Objects.requireNonNull(connectionFactory, "connectionFactory");
        this.startup = Objects.requireNonNull(startup, "startup");
    }

    /**
     * Applies the trail-table script once every singleton exists.
     *
     * <p>
     * Mirrors the blocking peer: a connection factory whose details are
     * contributed late — by Docker Compose or a Testcontainers service
     * connection — is not yet pointing at the real database at the moment
     * a script initializer would normally run. Waiting until the context
     * has finished starting costs nothing, because the trail is only
     * touched when an entity changes.
     * </p>
     */
    @Override
    public void afterSingletonsInstantiated() {

        startup.runScript("the entity-history schema", connectionFactory, SCHEMA_LOCATION);
    }
}
