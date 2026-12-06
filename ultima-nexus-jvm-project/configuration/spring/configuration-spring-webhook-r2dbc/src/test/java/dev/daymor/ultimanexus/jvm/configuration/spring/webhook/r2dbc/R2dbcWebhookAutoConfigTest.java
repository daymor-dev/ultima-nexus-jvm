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

import java.net.URI;
import java.time.Duration;
import java.util.List;
import java.util.Set;

import io.r2dbc.spi.ConnectionFactory;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.http.client.HttpClientSettings;
import org.springframework.boot.http.client.autoconfigure.reactive.ReactiveHttpClientAutoConfiguration;
import org.springframework.boot.http.client.reactive.ClientHttpConnectorBuilder;
import org.springframework.boot.test.context.assertj.AssertableApplicationContext;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.webclient.WebClientCustomizer;
import org.springframework.boot.webclient.autoconfigure.WebClientAutoConfiguration;
import org.springframework.http.client.reactive.ClientHttpConnector;
import reactor.adapter.JdkFlowAdapter;
import reactor.core.publisher.Mono;
import tools.jackson.databind.ObjectMapper;

import dev.daymor.ultimanexus.jvm.application.contract.webhook.EntityRef;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.ReactiveWebhookDispatchPort;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookDispatchResult;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookEvent;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookSubscription;
import dev.daymor.ultimanexus.jvm.configuration.spring.webhook.WebhookSupportAutoConfig;
import dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.webhook.ReactiveWebhookDeliveryPipeline;
import dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.webhook.ReactiveWebhookEventBridge;
import dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.webhook.ReactiveWebhookSchemaInitializer;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.webhook.WebhookSubscribableTypes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.mock;

/**
 * Boot-context test proving the reactive webhook dispatcher's client is built
 * from Spring Boot's HTTP client settings and connector builder, that an
 * application {@code WebClientCustomizer} has the last word over its
 * connector, and that the pipeline, event bridge and drain are wired only
 * when their inputs are present.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class R2dbcWebhookAutoConfigTest {

    /** The endpoint every delivery targets; never reached, the stub connectors refuse first. */
    private static final URI ENDPOINT = URI.create("http://subscriber.internal/hooks");

    /** The entity type the delivered event concerns, which the application offers as webhooks. */
    private static final String ENTITY_TYPE = "Order";

    /** The type of the delivered event, which the subscription accepts. */
    private static final String EVENT_TYPE = "order.created";

    /** The read timeout Spring Boot's registered settings carry. */
    private static final Duration BOOT_READ_TIMEOUT = Duration.ofSeconds(7);

    /** The label a connector the labelling builder creates refuses with, ahead of its read timeout. */
    private static final String BUILT = "built ";

    /** Separates a refusing connector's label from the URI it refuses. */
    private static final String SEPARATOR = " ";

    /** The label the connector an application customizer sets refuses with. */
    private static final String CUSTOMIZED = "customized ";

    /** Boot-context runner with the reactive store and dispatcher wiring over a stand-in connection factory. */
    private final ApplicationContextRunner runner
        = new ApplicationContextRunner().withBean(ConnectionFactory.class, () -> mock(ConnectionFactory.class))
            .withBean(ReactiveWebhookSchemaInitializer.class, () -> mock(ReactiveWebhookSchemaInitializer.class))
            .withBean(ObjectMapper.class, ObjectMapper::new)
            .withPropertyValues("ultima-nexus.webhook.endpoint.allowed-schemes=http,https",
                "ultima-nexus.webhook.endpoint.allow-private-addresses=true")
            .withConfiguration(AutoConfigurations.of(WebhookSupportAutoConfig.class, R2dbcWebhookAutoConfig.class,
                ReactiveWebhookAutoConfig.class));

    @Test
    void shouldBuildDispatcherConnectorFromBootSettingsWhenBootRegistersThem() {

        runner.withBean(ClientHttpConnectorBuilder.class, R2dbcWebhookAutoConfigTest::labellingBuilder)
            .withBean(HttpClientSettings.class, () -> HttpClientSettings.defaults().withReadTimeout(BOOT_READ_TIMEOUT))
            .run(context -> assertThat(deliver(context).detail())
                .contains(BUILT + BOOT_READ_TIMEOUT + SEPARATOR + ENDPOINT));
    }

    @Test
    void shouldCallThroughCustomizerConnectorWhenApplicationRegistersOne() {

        runner
            .withConfiguration(
                AutoConfigurations.of(ReactiveHttpClientAutoConfiguration.class, WebClientAutoConfiguration.class))
            .withBean(WebClientCustomizer.class, R2dbcWebhookAutoConfigTest::refusingCustomizer)
            .run(context -> assertThat(deliver(context).detail()).contains(CUSTOMIZED + ENDPOINT));
    }

    @Test
    void shouldWireTheReactiveEventBridgeWhenTheApplicationDeclaresSubscribableTypes() {

        runner.withBean(WebhookSubscribableTypes.class, () -> new WebhookSubscribableTypes(Set.of(ENTITY_TYPE)))
            .run(context -> assertThat(context).hasSingleBean(ReactiveWebhookEventBridge.class));
    }

    @Test
    void shouldLeaveTheReactiveEventBridgeOutWhenNoEntityIsSubscribable() {

        runner.run(context -> assertThat(context).doesNotHaveBean(ReactiveWebhookEventBridge.class));
    }

    @Test
    void shouldWireTheScheduledDrainWhenTheReactiveStoresArePresent() {

        runner.run(context -> assertThat(context).hasSingleBean(ScheduledReactiveWebhookDrain.class));
    }

    @Test
    void shouldLeaveThePipelineOutWhenNoReactiveStoreIsPresent() {

        new ApplicationContextRunner().withBean(ObjectMapper.class, ObjectMapper::new)
            .withConfiguration(AutoConfigurations.of(WebhookSupportAutoConfig.class, ReactiveWebhookAutoConfig.class))
            .run(context -> assertThat(context).doesNotHaveBean(ReactiveWebhookDeliveryPipeline.class));
    }

    private static WebhookDispatchResult deliver(final AssertableApplicationContext context) {

        final ReactiveWebhookDispatchPort dispatcher = context.getBean(ReactiveWebhookDispatchPort.class);
        final WebhookSubscription subscription = WebhookSubscription.of("sub_1", ENDPOINT, List.of(EVENT_TYPE), null);
        final WebhookEvent event = WebhookEvent.of("evt_1", EVENT_TYPE, EntityRef.of(ENTITY_TYPE, "42"), "{}");
        return JdkFlowAdapter.flowPublisherToFlux(dispatcher.dispatch(subscription, event, "secret")).blockFirst();
    }

    private static ClientHttpConnector refusingConnector(final String label) {

        return (method, uri, requestCallback) -> Mono.error(new IllegalStateException(label + uri));
    }

    private static WebClientCustomizer refusingCustomizer() {

        return builder -> builder.clientConnector(refusingConnector(CUSTOMIZED));
    }

    private static ClientHttpConnectorBuilder<ClientHttpConnector> labellingBuilder() {

        return settings -> refusingConnector(BUILT + settings.readTimeout() + SEPARATOR);
    }
}
