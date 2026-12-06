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

package dev.daymor.ultimanexus.jvm.configuration.spring.webhook;

import java.time.Clock;
import java.time.Duration;
import java.util.Objects;

import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.http.client.ClientHttpRequestFactoryBuilder;
import org.springframework.boot.http.client.HttpClientSettings;
import org.springframework.boot.restclient.RestClientCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.core.io.ResourceLoader;

import dev.daymor.ultimanexus.jvm.application.contract.tenancy.SystemWorkScope;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookDeliveryPort;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookDispatchPort;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookEndpointPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookRetryPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookSigner;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookSubscriptionPort;
import dev.daymor.ultimanexus.jvm.infrastructure.http.factory.RestClientBuilders;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.webhook.HttpWebhookDispatcher;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.webhook.WebhookCredentialFactory;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.webhook.WebhookDeliveryPipeline;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.webhook.WebhookEventBridge;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.webhook.WebhookEventTranslator;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.webhook.WebhookPayloadWriter;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.webhook.WebhookSubscribableTypes;

/**
 * Publishes the backend-agnostic half of the managed-webhook pipeline.
 *
 * <p>
 * The dispatcher, the pipeline, the event bridge and the drain are all
 * independent of where subscriptions are stored, so they are wired here and
 * the persistence-specific configurations only contribute the stores.
 * </p>
 *
 * <p>
 * The pipeline itself is conditional on both ports actually being present:
 * without a store to read from there is nothing to deliver, and declaring it
 * anyway would fail startup on a missing dependency rather than simply
 * leaving the feature inactive.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    WebhookDeliveryPipeline
 * @since  0.9.0
 */
// Ordered by name after the backend store configurations (this module knows none of them) so the port lookups
// below resolve against a fully-populated context. Without the ordering the bean conditions would see no registry
// yet, skip the pipeline, and leave every registered subscription permanently undelivered.
@AutoConfiguration(afterName = {
    "dev.daymor.ultimanexus.jvm.configuration.spring.webhook.jpa.JpaWebhookAutoConfig",
    "dev.daymor.ultimanexus.jvm.configuration.spring.webhook.r2dbc.R2dbcWebhookAutoConfig"
})
@EnableConfigurationProperties(WebhookProperties.class)
public class WebhookAutoConfig {

    /**
     * Publishes the dispatcher performing one signed attempt.
     *
     * <p>
     * Its client is built like the framework's other blocking HTTP clients —
     * see {@link RestClientBuilders}: on the request factory Spring Boot
     * configured from {@code spring.http.clients.*} (SSL bundle, redirects,
     * connect timeout), with each attempt's read timeout bounded by
     * {@code ultima-nexus.webhook.request-timeout}, then customized by every
     * {@link RestClientCustomizer} — Boot's own and the application's, which
     * has the last word, so an interceptor or a bound
     * {@code MockRestServiceServer} reaches webhook deliveries too. A connect
     * timeout Spring Boot leaves unset falls back to the request timeout, so
     * an unreachable subscriber never holds an attempt open indefinitely.
     * </p>
     *
     * <p>
     * Like the pipeline it serves, it is conditional on the blocking stores:
     * a reactive application delivers through its non-blocking peer and never
     * builds this client.
     * </p>
     *
     * @param  signer         produces the delivery's signature.
     * @param  properties     supplies the per-attempt timeout.
     * @param  factoryBuilder the request-factory builder Spring Boot
     *                        configured, when one is registered.
     * @param  settings       the HTTP client settings Spring Boot configured,
     *                        when registered.
     * @param  customizers    every {@link RestClientCustomizer} bean, applied
     *                        last in {@code @Order} order.
     * @param  resourceLoader the loader whose class loader detects the
     *                        request-factory builder when none is registered.
     * @param  endpointPolicy the policy an endpoint must satisfy at delivery time; its address check also
     *                        filters the connection.
     * @return                the dispatcher.
     */
    @Bean
    @ConditionalOnBean({
        WebhookSubscriptionPort.class, WebhookDeliveryPort.class
    })
    @ConditionalOnMissingBean(WebhookDispatchPort.class)
    public WebhookDispatchPort ultimaNexusWebhookDispatcher(
        final WebhookSigner signer, final WebhookProperties properties,
        final ObjectProvider<ClientHttpRequestFactoryBuilder<?>> factoryBuilder,
        final ObjectProvider<HttpClientSettings> settings, final ObjectProvider<RestClientCustomizer> customizers,
        final ResourceLoader resourceLoader, final WebhookEndpointPolicy endpointPolicy) {

        final @Nullable ClassLoader classLoader = resourceLoader.getClassLoader();
        final HttpClientSettings bootSettings = settings.getIfAvailable(HttpClientSettings::defaults);
        final Duration requestTimeout = properties.requestTimeout();
        final HttpClientSettings deliverySettings = WebhookClientSettings.restrict(bootSettings.withTimeouts(
            Objects.requireNonNullElse(bootSettings.connectTimeout(), requestTimeout), requestTimeout), endpointPolicy);
        // The system clock directly rather than an injected Clock bean: another auto-configuration already
        // publishes one conditionally, and a second conditional declaration would make which wins depend on order.
        return new HttpWebhookDispatcher(RestClientBuilders.create(
            factoryBuilder.getIfAvailable(() -> ClientHttpRequestFactoryBuilder.detect(classLoader)), deliverySettings,
            customizers.orderedStream().toList()), signer, Clock.systemUTC(), endpointPolicy);
    }

    /**
     * Publishes the pipeline recording and draining deliveries.
     *
     * @param  subscriptions the subscription registry.
     * @param  deliveries    the delivery record.
     * @param  dispatcher    performs one attempt.
     * @param  retryPolicy   the retry schedule.
     * @param  properties    supplies the claim lease.
     * @return               the delivery pipeline.
     */
    @Bean
    @ConditionalOnBean({
        WebhookSubscriptionPort.class, WebhookDeliveryPort.class
    })
    @ConditionalOnMissingBean(WebhookDeliveryPipeline.class)
    public WebhookDeliveryPipeline ultimaNexusWebhookDeliveryPipeline(
        final WebhookSubscriptionPort subscriptions, final WebhookDeliveryPort deliveries,
        final WebhookDispatchPort dispatcher, final WebhookRetryPolicy retryPolicy,
        final WebhookProperties properties) {

        return new WebhookDeliveryPipeline(subscriptions, deliveries, dispatcher, retryPolicy, Clock.systemUTC(),
            properties.claimLease());
    }

    /**
     * Publishes the bridge offering the application's domain events to the
     * blocking pipeline.
     *
     * <p>
     * Conditional on the application declaring which entity types are
     * subscribable: without that set there is nothing to offer, and on a
     * reactive application the non-blocking peer is wired instead.
     * </p>
     *
     * @param  pipeline          records what each event is owed to.
     * @param  subscribableTypes the entity types offered as webhooks.
     * @param  credentials       mints event identifiers.
     * @param  payloads          renders the delivered body.
     * @return                   the event bridge.
     */
    @Bean
    @ConditionalOnBean({
        WebhookDeliveryPipeline.class, WebhookSubscribableTypes.class
    })
    @ConditionalOnMissingBean(WebhookEventBridge.class)
    public WebhookEventBridge ultimaNexusWebhookEventBridge(
        final WebhookDeliveryPipeline pipeline, final WebhookSubscribableTypes subscribableTypes,
        final WebhookCredentialFactory credentials, final WebhookPayloadWriter payloads) {

        return new WebhookEventBridge(pipeline, new WebhookEventTranslator(subscribableTypes, credentials, payloads));
    }

    /**
     * Publishes the poll that attempts the deliveries that have come due.
     *
     * @param  pipeline        attempts the due deliveries.
     * @param  properties      supplies the batch size.
     * @param  systemWorkScope the scope each pass runs in, absent without
     *                         the tenancy runtime.
     * @return                 the scheduled drain.
     */
    @Bean
    @ConditionalOnBean(WebhookDeliveryPipeline.class)
    @ConditionalOnMissingBean(ScheduledWebhookDrain.class)
    public ScheduledWebhookDrain ultimaNexusScheduledWebhookDrain(
        final WebhookDeliveryPipeline pipeline, final WebhookProperties properties,
        final ObjectProvider<SystemWorkScope> systemWorkScope) {

        return new ScheduledWebhookDrain(pipeline, properties.batchSize(),
            systemWorkScope.getIfAvailable(SystemWorkScope::none));
    }
}
