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

package dev.daymor.ultimanexus.jvm.configuration.spring.client;

import java.io.IOException;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.http.client.ClientHttpRequestFactoryBuilder;
import org.springframework.boot.http.client.HttpClientSettings;
import org.springframework.boot.restclient.RestClientCustomizer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.http.client.ClientHttpRequestFactory;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.ObjectMapper;

import dev.daymor.ultimanexus.jvm.application.contract.client.ClientCodec;
import dev.daymor.ultimanexus.jvm.application.contract.client.ClientMethod;
import dev.daymor.ultimanexus.jvm.application.contract.client.ClientRequest;
import dev.daymor.ultimanexus.jvm.application.contract.client.ClientStreamTransport;
import dev.daymor.ultimanexus.jvm.application.contract.client.ClientTransport;
import dev.daymor.ultimanexus.jvm.infrastructure.client.jdk.JdkServiceEndpoint;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

/**
 * Boot-context test proving the typed-client auto-config creates the default
 * transport's requests through the request-factory builder Spring Boot
 * configured, lets an application {@code RestClientCustomizer} have the last
 * word, and registers a stream transport the context closes.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ClientAutoConfigTest {

    /** Sample logical service name. */
    private static final String SERVICE = "companies";

    /** The property prefix each service's connection details bind under. */
    private static final String SERVICE_PREFIX = "ultima-nexus.client.services." + SERVICE;

    /** The connect timeout a test configures for the service. */
    private static final Duration CONFIGURED_CONNECT = Duration.ofSeconds(1);

    /** The read timeout a test configures for the service. */
    private static final Duration CONFIGURED_READ = Duration.ofSeconds(5);

    /** The base URL a test configures for the service. */
    private static final String BASE_URL = "https://api.internal";

    /** The path a call through the transport targets. */
    private static final String PATH = "/1";

    /** The message the customizer's request factory refuses every call with. */
    private static final String REFUSAL = "customizer factory refused ";

    /** Boot-context runner with a RestClient builder, a codec, and the typed-client auto-config. */
    private final ApplicationContextRunner runner
        = new ApplicationContextRunner().withBean(RestClient.Builder.class, RestClient::builder)
            .withBean(ClientCodec.class, () -> new JacksonClientCodec(new ObjectMapper()))
            .withConfiguration(AutoConfigurations.of(ClientAutoConfig.class));

    @Test
    void shouldRegisterSingleRequestResponseTransportBesideStreamTransport() {

        runner.run(context -> assertThat(context).hasSingleBean(ClientTransport.class)
            .hasSingleBean(ClientStreamTransport.class));
    }

    @Test
    void shouldBuildCleartextAndSecureFactoriesFromBootBuilderWhenItCreatesJdkFactories() {

        final AtomicInteger built = new AtomicInteger();

        runner
            .withBean(ClientHttpRequestFactoryBuilder.class,
                () -> ClientHttpRequestFactoryBuilder.jdk().withCustomizer(factory -> built.incrementAndGet()))
            .run(context -> context.getBean(ClientTransport.class));

        assertThat(built).hasValue(2);
    }

    @Test
    void shouldBuildOneFactoryFromBootBuilderWhenItSpeaksHttp11OnCleartext() {

        final AtomicInteger built = new AtomicInteger();

        runner
            .withBean(ClientHttpRequestFactoryBuilder.class,
                () -> ClientHttpRequestFactoryBuilder.simple().withCustomizer(factory -> built.incrementAndGet()))
            .run(context -> context.getBean(ClientTransport.class));

        assertThat(built).hasValue(1);
    }

    @Test
    void shouldBuildServiceFactoryWithConfiguredTimeoutsWhenServiceSetsThem() {

        final List<HttpClientSettings> built = new ArrayList<>();

        runner.withBean(ClientHttpRequestFactoryBuilder.class, () -> recordingBuilder(built))
            .withPropertyValues(SERVICE_PREFIX + ".connect-timeout=" + CONFIGURED_CONNECT,
                SERVICE_PREFIX + ".read-timeout=" + CONFIGURED_READ)
            .run(context -> context.getBean(ClientTransport.class));

        assertThat(built).extracting(HttpClientSettings::connectTimeout, HttpClientSettings::readTimeout)
            .containsExactly(tuple(null, null), tuple(CONFIGURED_CONNECT, CONFIGURED_READ));
    }

    @Test
    void shouldOpenStreamThroughClientWithServiceConnectTimeoutWhenServiceSetsOne() {

        final ClientProperties properties = new ClientProperties(
            Map.of(SERVICE, new ClientProperties.Service(BASE_URL, CONFIGURED_CONNECT, CONFIGURED_READ)));

        final JdkServiceEndpoint endpoint = ClientServiceConnections.streamEndpoints(properties).get(SERVICE);

        try (HttpClient client = endpoint.httpClient()) {

            assertThat(client.connectTimeout()).contains(CONFIGURED_CONNECT);
        }
    }

    @Test
    void shouldCallThroughCustomizerRequestFactoryWhenServiceHasOwnTimeouts() {

        runner.withBean(RestClientCustomizer.class, () -> builder -> builder.requestFactory(refusingFactory()))
            .withPropertyValues(SERVICE_PREFIX + ".base-url=" + BASE_URL)
            .run(context -> assertThatThrownBy(() -> context.getBean(ClientTransport.class)
                .send(ClientRequest.builder(ClientMethod.GET, SERVICE, PATH).build()))
                .hasRootCauseMessage(REFUSAL + BASE_URL + PATH));
    }

    @Test
    void shouldRegisterStreamTransportThatContextClosesWithItsClients() {

        runner
            .run(context -> assertThat(context.getBean(ClientStreamTransport.class)).isInstanceOf(AutoCloseable.class));
    }

    private static ClientHttpRequestFactory refusingFactory() {

        return (uri, method) -> {

            throw new IOException(REFUSAL + uri);
        };
    }

    private static ClientHttpRequestFactoryBuilder<SimpleClientHttpRequestFactory> recordingBuilder(
        final List<HttpClientSettings> built) {

        return settings -> {

            built.add(settings);
            return new SimpleClientHttpRequestFactory();
        };
    }
}
