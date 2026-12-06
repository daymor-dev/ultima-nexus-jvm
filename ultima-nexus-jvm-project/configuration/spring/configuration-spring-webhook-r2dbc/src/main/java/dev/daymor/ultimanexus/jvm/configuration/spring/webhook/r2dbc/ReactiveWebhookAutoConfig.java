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

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.http.client.HttpClientSettings;
import org.springframework.boot.http.client.reactive.ClientHttpConnectorBuilder;
import org.springframework.boot.webclient.WebClientCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.http.client.reactive.ClientHttpConnector;
import org.springframework.web.reactive.function.client.WebClient;

import dev.daymor.ultimanexus.jvm.application.contract.webhook.ReactiveWebhookDeliveryPort;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.ReactiveWebhookDispatchPort;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.ReactiveWebhookSubscriptionPort;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookEndpointPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookRetryPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookSigner;
import dev.daymor.ultimanexus.jvm.configuration.spring.webhook.WebhookClientSettings;
import dev.daymor.ultimanexus.jvm.configuration.spring.webhook.WebhookProperties;
import dev.daymor.ultimanexus.jvm.infrastructure.http.webclient.WebClientSetup;
import dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.webhook.ReactiveHttpWebhookDispatcher;
import dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.webhook.ReactiveWebhookDeliveryPipeline;
import dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.webhook.ReactiveWebhookEventBridge;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.webhook.WebhookCredentialFactory;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.webhook.WebhookEventTranslator;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.webhook.WebhookPayloadWriter;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.webhook.WebhookSubscribableTypes;

/**
 * Publishes the non-blocking managed-webhook pipeline over the reactive
 * stores: the dispatcher, the delivery pipeline, the bridge offering each
 * committed domain event to it and the poll that attempts what has come due.
 *
 * <p>
 * Held apart from the stores for the same reason as the blocking wiring: it
 * reads them, so it runs after the configuration that publishes them, and
 * only when both are present — without a store to read from there is nothing
 * to deliver, and declaring the pipeline anyway would fail startup on a
 * missing dependency rather than simply leaving the feature inactive.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    ReactiveWebhookDeliveryPipeline
 * @since  0.9.0
 */
@AutoConfiguration(after = R2dbcWebhookAutoConfig.class)
@ConditionalOnBean({
    ReactiveWebhookSubscriptionPort.class, ReactiveWebhookDeliveryPort.class
})
public class ReactiveWebhookAutoConfig {

    /**
     * Publishes the non-blocking dispatcher.
     *
     * <p>
     * Its client is built like the framework's reactive HTTP client — see
     * {@link WebClientSetup}: on the connector Spring Boot registered or
     * creates from {@code spring.http.clients.*} (timeouts, SSL bundle,
     * redirects), routed by scheme on a JDK connector so a cleartext delivery
     * never attempts the deprecated {@code h2c} upgrade, then customized by
     * every {@link WebClientCustomizer} (codecs, observation, and the
     * application's own, which has the last word).
     * </p>
     *
     * @param  signer           produces the delivery's signature.
     * @param  properties       supplies the per-attempt timeout.
     * @param  connectorBuilder the connector builder Spring Boot configured,
     *                          when one is registered.
     * @param  settings         the HTTP client settings Spring Boot
     *                          configured, when registered.
     * @param  customizers      every {@link WebClientCustomizer} bean,
     *                          applied last in {@code @Order} order.
     * @param  beanFactory      the factory whose class loader detects the
     *                          connector builder when none is registered, and
     *                          which identifies Boot's connector customizer.
     * @param  endpointPolicy   which endpoints a delivery may be sent to; its address check also filters the
     *                          connection.
     * @return                  the reactive dispatcher.
     */
    @Bean
    @ConditionalOnMissingBean(ReactiveWebhookDispatchPort.class)
    public ReactiveWebhookDispatchPort ultimaNexusReactiveWebhookDispatcher(
        final WebhookSigner signer, final WebhookProperties properties,
        final ObjectProvider<ClientHttpConnectorBuilder<?>> connectorBuilder,
        final ObjectProvider<HttpClientSettings> settings, final ObjectProvider<WebClientCustomizer> customizers,
        final ConfigurableListableBeanFactory beanFactory, final WebhookEndpointPolicy endpointPolicy) {

        final WebClientSetup setup = WebClientSetup.resolve(connectorBuilder,
            beanFactory.getBeanProvider(ClientHttpConnector.class), settings, customizers, beanFactory);
        // A connector Spring Boot registered is built from settings that know nothing of the endpoint policy, so
        // the delivery client always builds its own from the restricted settings.
        final WebClient.Builder builder = new WebClientSetup(setup.connectorBuilder(),
            WebhookClientSettings.restrict(setup.settings(), endpointPolicy), null, setup.customizers())
            .sharedBuilder();
        return new ReactiveHttpWebhookDispatcher(builder, signer, Clock.systemUTC(), properties.requestTimeout(),
            endpointPolicy);
    }

    /**
     * Publishes the non-blocking delivery pipeline.
     *
     * @param  subscriptions the reactive subscription registry.
     * @param  deliveries    the reactive delivery record.
     * @param  dispatcher    performs one attempt.
     * @param  retryPolicy   the retry schedule.
     * @param  properties    supplies the claim lease.
     * @return               the reactive delivery pipeline.
     */
    @Bean
    @ConditionalOnMissingBean(ReactiveWebhookDeliveryPipeline.class)
    public ReactiveWebhookDeliveryPipeline ultimaNexusReactiveWebhookDeliveryPipeline(
        final ReactiveWebhookSubscriptionPort subscriptions, final ReactiveWebhookDeliveryPort deliveries,
        final ReactiveWebhookDispatchPort dispatcher, final WebhookRetryPolicy retryPolicy,
        final WebhookProperties properties) {

        return new ReactiveWebhookDeliveryPipeline(subscriptions, deliveries, dispatcher, retryPolicy,
            Clock.systemUTC(), properties.claimLease());
    }

    /**
     * Publishes the bridge offering each committed domain event to the
     * reactive pipeline.
     *
     * <p>
     * Conditional on the application declaring which entity types are
     * subscribable: without that set there is nothing to offer.
     * </p>
     *
     * @param  pipeline          records what each event is owed to.
     * @param  subscribableTypes the entity types offered as webhooks.
     * @param  credentials       mints event identifiers.
     * @param  payloads          renders the delivered body.
     * @return                   the reactive event bridge.
     */
    @Bean
    @ConditionalOnBean({
        ReactiveWebhookDeliveryPipeline.class, WebhookSubscribableTypes.class
    })
    @ConditionalOnMissingBean(ReactiveWebhookEventBridge.class)
    public ReactiveWebhookEventBridge ultimaNexusReactiveWebhookEventBridge(
        final ReactiveWebhookDeliveryPipeline pipeline, final WebhookSubscribableTypes subscribableTypes,
        final WebhookCredentialFactory credentials, final WebhookPayloadWriter payloads) {

        return new ReactiveWebhookEventBridge(pipeline,
            new WebhookEventTranslator(subscribableTypes, credentials, payloads));
    }

    /**
     * Publishes the poll that attempts the deliveries that have come due.
     *
     * <p>
     * Like its blocking peer it runs only in an application that enables
     * scheduling: the poll is what delivers, so a registry without it accepts
     * subscriptions that are never delivered.
     * </p>
     *
     * @param  pipeline   attempts the due deliveries.
     * @param  properties supplies the batch size.
     * @return            the scheduled reactive drain.
     */
    @Bean
    @ConditionalOnBean(ReactiveWebhookDeliveryPipeline.class)
    @ConditionalOnMissingBean(ScheduledReactiveWebhookDrain.class)
    public ScheduledReactiveWebhookDrain ultimaNexusScheduledReactiveWebhookDrain(
        final ReactiveWebhookDeliveryPipeline pipeline, final WebhookProperties properties) {

        return new ScheduledReactiveWebhookDrain(pipeline, properties.batchSize());
    }
}
