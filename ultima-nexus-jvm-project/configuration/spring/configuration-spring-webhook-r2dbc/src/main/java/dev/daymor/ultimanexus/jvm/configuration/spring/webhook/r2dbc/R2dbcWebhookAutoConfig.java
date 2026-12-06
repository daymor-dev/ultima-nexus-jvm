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

package dev.daymor.ultimanexus.jvm.configuration.spring.webhook.r2dbc;

import java.time.Clock;

import io.r2dbc.spi.ConnectionFactory;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnSingleCandidate;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.r2dbc.core.binding.BindMarkersFactory;

import dev.daymor.ultimanexus.jvm.application.contract.webhook.ReactiveWebhookDeliveryPort;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.ReactiveWebhookSubscriptionPort;
import dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.startup.StartupBlocking;
import dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.webhook.R2dbcWebhookDeliveryStore;
import dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.webhook.R2dbcWebhookSubscriptionStore;
import dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.webhook.ReactiveWebhookSchemaInitializer;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.webhook.WebhookCredentialFactory;

/**
 * Publishes the non-blocking subscription registry and delivery record, and
 * the tables they live in.
 *
 * <p>
 * The stores run over a {@link DatabaseClient} built from the application's
 * reactive {@link ConnectionFactory} rather than over a {@code DatabaseClient}
 * bean: that bean comes from Spring Data R2DBC's auto-configuration, which is
 * not always present and is not ordered before this one, so requiring it could
 * leave the webhook registry silently unwired. A client created over the same
 * connection factory joins the same reactive transactions. The pipeline that
 * reads these stores is wired by {@link ReactiveWebhookAutoConfig}.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    R2dbcWebhookSubscriptionStore
 * @since  0.9.0
 */
// Ordered by name so this module needs no spring-boot-r2dbc dependency; the ordering is what makes the bean
// condition below see the connection factory rather than run ahead of it.
@AutoConfiguration(afterName = "org.springframework.boot.r2dbc.autoconfigure.R2dbcAutoConfiguration")
@ConditionalOnClass({
    ConnectionFactory.class, DatabaseClient.class
})
@ConditionalOnSingleCandidate(ConnectionFactory.class)
public class R2dbcWebhookAutoConfig {

    /**
     * Publishes the initializer provisioning the registry and delivery tables
     * over the reactive connection factory.
     *
     * <p>
     * Not registered when {@code ultima-nexus.webhook.initialize-schema} is {@code false}, because the application's
     * generated migration chain creates the table.
     * </p>
     *
     * @param  connectionFactory the application's reactive connection factory.
     * @param  environment       the application's environment, read for the startup timeout.
     * @return                   the schema initializer.
     */
    @Bean
    @ConditionalOnProperty(prefix = "ultima-nexus.webhook", name = "initialize-schema", matchIfMissing = true)
    @ConditionalOnMissingBean(ReactiveWebhookSchemaInitializer.class)
    public ReactiveWebhookSchemaInitializer ultimaNexusReactiveWebhookSchemaInitializer(
        final ConnectionFactory connectionFactory, final Environment environment) {

        return new ReactiveWebhookSchemaInitializer(connectionFactory, StartupBlocking.from(environment));
    }

    /**
     * Publishes the non-blocking subscription registry.
     *
     * @param  connectionFactory the connection the statements run over.
     * @param  credentials       mints identifiers and secrets.
     * @return                   the reactive subscription registry.
     */
    @Bean
    @ConditionalOnMissingBean(ReactiveWebhookSubscriptionPort.class)
    public ReactiveWebhookSubscriptionPort ultimaNexusReactiveWebhookSubscriptionStore(
        final ConnectionFactory connectionFactory, final WebhookCredentialFactory credentials) {

        return new R2dbcWebhookSubscriptionStore(postgresClient(connectionFactory), credentials, Clock.systemUTC());
    }

    /**
     * Publishes the non-blocking delivery record.
     *
     * @param  connectionFactory the connection the statements run over.
     * @param  credentials       mints delivery identifiers.
     * @return                   the reactive delivery record.
     */
    @Bean
    @ConditionalOnMissingBean(ReactiveWebhookDeliveryPort.class)
    public ReactiveWebhookDeliveryPort ultimaNexusReactiveWebhookDeliveryStore(
        final ConnectionFactory connectionFactory, final WebhookCredentialFactory credentials) {

        return new R2dbcWebhookDeliveryStore(postgresClient(connectionFactory), credentials);
    }

    // The PostgreSQL bind markers are given rather than detected: the statements are PostgreSQL's (SKIP LOCKED,
    // RETURNING), and detecting the dialect would open a connection while the context is still being built.
    private static DatabaseClient postgresClient(final ConnectionFactory connectionFactory) {

        return DatabaseClient.builder()
            .connectionFactory(connectionFactory)
            .bindMarkers(BindMarkersFactory.indexed("$", 1))
            .build();
    }
}
