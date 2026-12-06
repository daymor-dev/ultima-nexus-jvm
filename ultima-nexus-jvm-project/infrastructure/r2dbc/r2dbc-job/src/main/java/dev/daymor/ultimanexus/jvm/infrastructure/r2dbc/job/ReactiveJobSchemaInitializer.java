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

package dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.job;

import java.util.Objects;

import io.r2dbc.spi.ConnectionFactory;
import org.springframework.beans.factory.SmartInitializingSingleton;

import dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.startup.StartupBlocking;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.job.JobSchemaScript;

/**
 * Provisions the background-job table at startup, on a reactive R2DBC
 * connection.
 *
 * <p>
 * The reactive peer of the relational initializer, running the same
 * idempotent script so the table is identical on either stack. It runs once
 * every singleton exists: a connection factory whose details are contributed
 * late — by Docker Compose or a Testcontainers service connection — is only
 * then pointing at the real database.
 * </p>
 *
 * {@snippet :
 *
 * new ReactiveJobSchemaInitializer(connectionFactory).afterSingletonsInstantiated();
 * }
 *
 * @author Malcolm Rozé
 * @see    R2dbcJobStore
 * @since  0.9.0
 */
public class ReactiveJobSchemaInitializer implements SmartInitializingSingleton {

    /** The connection factory the table is provisioned over. */
    private final ConnectionFactory connectionFactory;

    /** Bounds the wait on the database. */
    private final StartupBlocking startup;

    /**
     * Creates an initializer over the application's connection factory.
     *
     * @param connectionFactory the application's reactive connection factory.
     */
    public ReactiveJobSchemaInitializer(final ConnectionFactory connectionFactory) {

        this(connectionFactory, StartupBlocking.defaults());
    }

    /**
     * Creates an initializer whose wait on the database is bounded by the given helper.
     *
     * @param connectionFactory the application's reactive connection factory.
     * @param startup           bounds the wait on the database.
     */
    public ReactiveJobSchemaInitializer(final ConnectionFactory connectionFactory, final StartupBlocking startup) {

        this.connectionFactory = Objects.requireNonNull(connectionFactory, "connectionFactory");
        this.startup = Objects.requireNonNull(startup, "startup");
    }

    /**
     * Runs the schema script once every singleton exists.
     */
    @Override
    public void afterSingletonsInstantiated() {

        startup.runScript("the background-job schema", connectionFactory, JobSchemaScript.LOCATION);
    }
}
