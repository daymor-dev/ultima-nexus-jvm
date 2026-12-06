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

package dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.webhook;

import java.util.Objects;

import io.r2dbc.spi.ConnectionFactory;
import org.springframework.beans.factory.SmartInitializingSingleton;

import dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.startup.StartupBlocking;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.webhook.WebhookSchemaScript;

/**
 * Provisions the subscription-registry and delivery tables at startup, on a
 * reactive R2DBC connection.
 *
 * <p>
 * The reactive peer of the relational store's initializer, running the same
 * idempotent script — see {@link WebhookSchemaScript} — so the tables are
 * identical on either stack. An application that already manages them through
 * its own migrations keeps that definition and this initializer becomes a
 * no-op.
 * </p>
 *
 * {@snippet :
 *
 * ReactiveWebhookSchemaInitializer initializer = new ReactiveWebhookSchemaInitializer(connectionFactory);
 * }
 *
 * @author Malcolm Rozé
 * @see    R2dbcWebhookSubscriptionStore
 * @since  0.9.0
 */
public class ReactiveWebhookSchemaInitializer implements SmartInitializingSingleton {

    /** The connection factory the tables are provisioned over. */
    private final ConnectionFactory connectionFactory;

    /** Bounds the wait on the database. */
    private final StartupBlocking startup;

    /**
     * Creates an initializer provisioning the tables over the given
     * connection factory.
     *
     * @param connectionFactory the application's reactive connection factory.
     */
    public ReactiveWebhookSchemaInitializer(final ConnectionFactory connectionFactory) {

        this(connectionFactory, StartupBlocking.defaults());
    }

    /**
     * Creates an initializer whose wait on the database is bounded by the given helper.
     *
     * @param connectionFactory the application's reactive connection factory.
     * @param startup           bounds the wait on the database.
     */
    public ReactiveWebhookSchemaInitializer(final ConnectionFactory connectionFactory, final StartupBlocking startup) {

        this.connectionFactory = Objects.requireNonNull(connectionFactory, "connectionFactory");
        this.startup = Objects.requireNonNull(startup, "startup");
    }

    /**
     * Runs the schema script once every singleton exists.
     *
     * <p>
     * A connection factory whose details are contributed late — by Docker
     * Compose or a Testcontainers service connection — is not yet pointing at
     * the real database at the moment a script initializer would normally
     * run. Waiting until the context has finished starting costs nothing,
     * because the tables are only touched once a subscriber registers or an
     * entity changes.
     * </p>
     */
    @Override
    public void afterSingletonsInstantiated() {

        startup.runScript("the webhook schema", connectionFactory, WebhookSchemaScript.LOCATION);
    }
}
