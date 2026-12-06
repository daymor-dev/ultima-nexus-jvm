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

package dev.daymor.ultimanexus.jvm.configuration.spring.webhook.jpa;

import java.time.Clock;

import javax.sql.DataSource;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnSingleCandidate;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;

import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookDeliveryPort;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookSubscriptionPort;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.webhook.WebhookCredentialFactory;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.webhook.jpa.JdbcWebhookDeliveryStore;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.webhook.jpa.JdbcWebhookSubscriptionStore;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.webhook.jpa.WebhookSchemaInitializer;

/**
 * Publishes the relational subscription registry and delivery record.
 *
 * <p>
 * The bean condition is safe only because of the explicit {@code after}
 * ordering: it sees the bean definitions processed so far, and without the
 * ordering this configuration would run before the data source is defined and
 * silently skip itself — leaving the registry with nowhere to store
 * subscriptions. It is also required, because spring-jdbc on the classpath
 * does not imply the application defines a data source, and a data-source-less
 * application would otherwise fail at startup on the injected type.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    JdbcWebhookSubscriptionStore
 * @since  0.9.0
 */
@AutoConfiguration(after = DataSourceAutoConfiguration.class)
@ConditionalOnClass({
    JdbcTemplate.class, DataSource.class
})
@ConditionalOnSingleCandidate(DataSource.class)
public class JpaWebhookAutoConfig {

    /**
     * Provisions the registry and delivery tables at startup.
     *
     * <p>
     * Not registered when {@code ultima-nexus.webhook.initialize-schema} is {@code false}, because the application's
     * generated migration chain creates the table.
     * </p>
     *
     * @param  dataSource the data source the tables live in.
     * @return            the schema initializer.
     */
    @Bean
    @ConditionalOnProperty(prefix = "ultima-nexus.webhook", name = "initialize-schema", matchIfMissing = true)
    @ConditionalOnMissingBean(WebhookSchemaInitializer.class)
    public WebhookSchemaInitializer ultimaNexusWebhookSchemaInitializer(final DataSource dataSource) {

        return new WebhookSchemaInitializer(dataSource);
    }

    /**
     * Publishes the relational subscription registry.
     *
     * @param  dataSource  the data source the registry lives in.
     * @param  credentials mints identifiers and secrets.
     * @return             the subscription registry.
     */
    @Bean
    @ConditionalOnMissingBean(WebhookSubscriptionPort.class)
    public WebhookSubscriptionPort ultimaNexusWebhookSubscriptionStore(
        final DataSource dataSource, final WebhookCredentialFactory credentials) {

        return new JdbcWebhookSubscriptionStore(new JdbcTemplate(dataSource), credentials, Clock.systemUTC());
    }

    /**
     * Publishes the relational delivery record.
     *
     * @param  dataSource  the data source the deliveries live in.
     * @param  credentials mints delivery identifiers.
     * @return             the delivery record.
     */
    @Bean
    @ConditionalOnMissingBean(WebhookDeliveryPort.class)
    public WebhookDeliveryPort ultimaNexusWebhookDeliveryStore(
        final DataSource dataSource, final WebhookCredentialFactory credentials) {

        return new JdbcWebhookDeliveryStore(JdbcClient.create(dataSource), credentials);
    }
}
