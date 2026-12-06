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

package dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.aiquota;

import java.util.Objects;

import io.r2dbc.spi.ConnectionFactory;
import org.springframework.beans.factory.SmartInitializingSingleton;

import dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.startup.StartupBlocking;

/**
 * Provisions the usage table at startup, over the reactive connection factory.
 *
 * <p>
 * Runs once every singleton exists, because a connection factory whose
 * details are contributed late (Docker Compose, a Testcontainers service
 * connection) only then points at the real database. The script is
 * idempotent.
 * </p>
 *
 * {@snippet :
 *
 * new AiUsageSchemaInitializer(connectionFactory).afterSingletonsInstantiated();
 * }
 *
 * @author Malcolm Rozé
 * @see    R2dbcAiUsageLedger
 * @since  0.9.0
 */
public class AiUsageSchemaInitializer implements SmartInitializingSingleton {

    /** The connection factory the table is provisioned over. */
    private final ConnectionFactory connectionFactory;

    /** Bounds the wait on the database. */
    private final StartupBlocking startup;

    /**
     * Creates an initializer over the application's connection factory.
     *
     * @param factory the application's reactive connection factory.
     */
    public AiUsageSchemaInitializer(final ConnectionFactory factory) {

        this(factory, StartupBlocking.defaults());
    }

    /**
     * Creates an initializer whose wait on the database is bounded by the given helper.
     *
     * @param factory the application's reactive connection factory.
     * @param startup bounds the wait on the database.
     */
    public AiUsageSchemaInitializer(final ConnectionFactory factory, final StartupBlocking startup) {

        this.connectionFactory = Objects.requireNonNull(factory, "factory");
        this.startup = Objects.requireNonNull(startup, "startup");
    }

    /** Runs the schema script once every singleton exists. */
    @Override
    public void afterSingletonsInstantiated() {

        startup.runScript("the AI usage ledger schema", connectionFactory, AiUsageSchemaScript.LOCATION);
    }
}
