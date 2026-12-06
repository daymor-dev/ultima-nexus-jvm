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

package dev.daymor.ultimanexus.jvm.configuration.spring.http;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.http.client.HttpClientSettings;
import org.springframework.boot.http.client.autoconfigure.reactive.ReactiveHttpClientAutoConfiguration;
import org.springframework.boot.http.client.reactive.ClientHttpConnectorBuilder;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.webclient.WebClientCustomizer;
import org.springframework.boot.webclient.autoconfigure.WebClientAutoConfiguration;
import org.springframework.http.client.reactive.ClientHttpConnector;
import org.springframework.http.client.reactive.JdkClientHttpConnector;
import reactor.adapter.JdkFlowAdapter;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.discovery.BlockingServiceResolverAdapter;
import dev.daymor.ultimanexus.jvm.application.contract.discovery.ReactiveServiceResolverPort;
import dev.daymor.ultimanexus.jvm.application.contract.discovery.RoundRobinInstanceSelector;
import dev.daymor.ultimanexus.jvm.application.contract.discovery.StaticServiceResolver;
import dev.daymor.ultimanexus.jvm.application.contract.http.HttpMethod;
import dev.daymor.ultimanexus.jvm.application.contract.http.HttpRequest;
import dev.daymor.ultimanexus.jvm.application.contract.http.ReactiveHttpClientPort;
import dev.daymor.ultimanexus.jvm.infrastructure.http.webclient.WebClientHttpClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

/**
 * Boot-context test proving the reactive HTTP-client auto-config builds its
 * client on the connector Spring Boot registered or on one created from Boot's
 * settings, gives each configured service a connector carrying its own
 * timeouts that Boot's shared connector does not replace, and lets an
 * application {@code WebClientCustomizer} have the last word.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveHttpClientAutoConfigTest {

    /** Sample logical service name. */
    private static final String SERVICE = "billing";

    /** The base URL the resolver answers for the service. */
    private static final String BASE_URL = "https://billing.internal";

    /** The path every call targets. */
    private static final String INVOICES = "/invoices";

    /** The property prefix each service's connection details bind under. */
    private static final String SERVICE_PREFIX = "ultima-nexus.http.services." + SERVICE;

    /** The connect timeout a test configures for the service. */
    private static final Duration CONFIGURED_CONNECT = Duration.ofSeconds(1);

    /** The read timeout a test configures for the service. */
    private static final Duration CONFIGURED_READ = Duration.ofSeconds(5);

    /** The label a connector the recording builder creates refuses with, ahead of its read timeout. */
    private static final String BUILT = "built ";

    /** The property configuring the service's read timeout. */
    private static final String READ_TIMEOUT_PROPERTY = SERVICE_PREFIX + ".read-timeout=" + CONFIGURED_READ;

    /** Separates a refusing connector's label from the URI it refuses. */
    private static final String SEPARATOR = " ";

    /** The label the connector an application customizer sets refuses with. */
    private static final String CUSTOMIZED = "customized ";

    /** The label a connector registered as a bean refuses with. */
    private static final String REGISTERED = "registered ";

    /** Boot-context runner with a reactive resolver and the reactive HTTP-client auto-config. */
    private final ApplicationContextRunner runner = new ApplicationContextRunner()
        .withBean(ReactiveServiceResolverPort.class,
            () -> new BlockingServiceResolverAdapter(
                new StaticServiceResolver(Map.of(SERVICE, List.of(BASE_URL)), new RoundRobinInstanceSelector())))
        .withConfiguration(AutoConfigurations.of(ReactiveHttpClientAutoConfig.class));

    @Test
    void shouldRegisterWebClientBackendByDefault() {

        runner.run(context -> assertThat(context.getBean(ReactiveHttpClientPort.class))
            .isInstanceOf(WebClientHttpClient.class));
    }

    @Test
    void shouldBuildConnectorFromBootSettingsWhenNoConnectorIsRegistered() {

        final List<HttpClientSettings> built = new ArrayList<>();

        runner.withBean(ClientHttpConnectorBuilder.class, () -> recordingBuilder(built))
            .run(context -> context.getBean(ReactiveHttpClientPort.class));

        assertThat(built).hasSize(1);
    }

    @Test
    void shouldUseRegisteredConnectorWhenConnectorBuilderIsNotJdk() {

        final List<HttpClientSettings> built = new ArrayList<>();

        runner.withBean(ClientHttpConnectorBuilder.class, () -> recordingBuilder(built))
            .withBean(ClientHttpConnector.class, JdkClientHttpConnector::new)
            .run(context -> context.getBean(ReactiveHttpClientPort.class));

        assertThat(built).isEmpty();
    }

    @Test
    void shouldCallThroughRegisteredConnectorWhenItIsNotJdk() {

        runner.withBean(ClientHttpConnectorBuilder.class, ClientHttpConnectorBuilder::jdk)
            .withBean(ClientHttpConnector.class, () -> refusingConnector(REGISTERED))
            .run(context -> assertThatThrownBy(() -> fetchInvoices(context.getBean(ReactiveHttpClientPort.class)))
                .hasRootCauseMessage(REGISTERED + BASE_URL + INVOICES));
    }

    @Test
    void shouldBuildServiceConnectorWithConfiguredTimeoutsWhenServiceSetsThem() {

        final List<HttpClientSettings> built = new ArrayList<>();

        runner.withBean(ClientHttpConnectorBuilder.class, () -> recordingBuilder(built))
            .withPropertyValues(SERVICE_PREFIX + ".connect-timeout=" + CONFIGURED_CONNECT, READ_TIMEOUT_PROPERTY)
            .run(context -> context.getBean(ReactiveHttpClientPort.class));

        assertThat(built).extracting(HttpClientSettings::connectTimeout, HttpClientSettings::readTimeout)
            .containsExactly(tuple(null, null), tuple(CONFIGURED_CONNECT, CONFIGURED_READ));
    }

    @Test
    void shouldCallThroughServiceConnectorWhenBootAppliesItsSharedConnector() {

        runner
            .withConfiguration(
                AutoConfigurations.of(ReactiveHttpClientAutoConfiguration.class, WebClientAutoConfiguration.class))
            .withBean(ClientHttpConnectorBuilder.class, ReactiveHttpClientAutoConfigTest::labellingBuilder)
            .withPropertyValues(READ_TIMEOUT_PROPERTY)
            .run(context -> assertThatThrownBy(() -> fetchInvoices(context.getBean(ReactiveHttpClientPort.class)))
                .hasRootCauseMessage(BUILT + CONFIGURED_READ + SEPARATOR + BASE_URL + INVOICES));
    }

    @Test
    void shouldCallThroughCustomizerConnectorWhenServiceHasNoEntry() {

        runner.withBean(WebClientCustomizer.class, ReactiveHttpClientAutoConfigTest::refusingCustomizer)
            .run(context -> assertThatThrownBy(() -> fetchInvoices(context.getBean(ReactiveHttpClientPort.class)))
                .hasRootCauseMessage(CUSTOMIZED + BASE_URL + INVOICES));
    }

    @Test
    void shouldCallThroughCustomizerConnectorWhenServiceHasOwnTimeouts() {

        runner
            .withConfiguration(
                AutoConfigurations.of(ReactiveHttpClientAutoConfiguration.class, WebClientAutoConfiguration.class))
            .withBean(WebClientCustomizer.class, ReactiveHttpClientAutoConfigTest::refusingCustomizer)
            .withPropertyValues(READ_TIMEOUT_PROPERTY)
            .run(context -> assertThatThrownBy(() -> fetchInvoices(context.getBean(ReactiveHttpClientPort.class)))
                .hasRootCauseMessage(CUSTOMIZED + BASE_URL + INVOICES));
    }

    private static void fetchInvoices(final ReactiveHttpClientPort client) {

        JdkFlowAdapter
            .flowPublisherToFlux(client.send(HttpRequest.of(HttpMethod.GET, SERVICE, INVOICES, null), String.class))
            .blockFirst();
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

    private static
        ClientHttpConnectorBuilder<JdkClientHttpConnector> recordingBuilder(final List<HttpClientSettings> built) {

        return settings -> {

            built.add(settings);
            return new JdkClientHttpConnector();
        };
    }
}
