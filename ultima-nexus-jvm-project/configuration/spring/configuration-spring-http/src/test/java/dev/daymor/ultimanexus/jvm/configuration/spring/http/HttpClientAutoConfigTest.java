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

import java.io.IOException;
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
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.ClientHttpRequestFactory;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import dev.daymor.ultimanexus.jvm.application.contract.discovery.RoundRobinInstanceSelector;
import dev.daymor.ultimanexus.jvm.application.contract.discovery.ServiceResolverPort;
import dev.daymor.ultimanexus.jvm.application.contract.discovery.StaticServiceResolver;
import dev.daymor.ultimanexus.jvm.application.contract.http.HttpClientPort;
import dev.daymor.ultimanexus.jvm.application.contract.http.HttpMethod;
import dev.daymor.ultimanexus.jvm.application.contract.http.HttpRequest;
import dev.daymor.ultimanexus.jvm.application.contract.http.HttpResponse;
import dev.daymor.ultimanexus.jvm.infrastructure.http.rest.RestClientHttpClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

/**
 * Boot-context test proving the HTTP-client auto-config registers the
 * {@code RestClient} backend by default, binds the per-service
 * properties, lets an application {@code RestClientCustomizer} have the last
 * word, and backs off when the application supplies its own client.
 *
 * @author Malcolm Rozé
 */
class HttpClientAutoConfigTest {

    /** Sample logical service name. */
    private static final String SERVICE = "billing";

    /** Sample service base URL. */
    private static final String BASE_URL = "https://billing.internal";

    /** The property prefix each service's connection details bind under. */
    private static final String SERVICE_PREFIX = "ultima-nexus.http.services." + SERVICE;

    /** The property key supplying the service's single base URL. */
    private static final String BASE_URL_KEY = SERVICE_PREFIX + ".base-url";

    /** The property assignment supplying the service's single base URL. */
    private static final String BASE_URL_PROPERTY = BASE_URL_KEY + '=' + BASE_URL;

    /** The connect timeout a test configures for the service. */
    private static final Duration CONFIGURED_CONNECT = Duration.ofSeconds(1);

    /** The read timeout a test configures for the service. */
    private static final Duration CONFIGURED_READ = Duration.ofSeconds(5);

    /** The connect timeout a service gets when it sets none. */
    private static final Duration DEFAULT_CONNECT = Duration.ofSeconds(2);

    /** The path every call through the client targets. */
    private static final String INVOICES = "/invoices";

    /** The message the customizer's request factory refuses every call with. */
    private static final String REFUSAL = "customizer factory refused ";

    /** The read timeout a service gets when it sets none. */
    private static final Duration DEFAULT_READ = Duration.ofSeconds(30);

    /** Boot-context runner with a RestClient builder, a resolver, and the HTTP-client auto-config. */
    private final ApplicationContextRunner runner
        = new ApplicationContextRunner().withBean(RestClient.Builder.class, RestClient::builder)
            .withBean(ServiceResolverPort.class,
                () -> new StaticServiceResolver(Map.of(SERVICE, List.of(BASE_URL)), new RoundRobinInstanceSelector()))
            .withConfiguration(AutoConfigurations.of(HttpClientAutoConfig.class));

    @Test
    void shouldRegisterRestClientBackendByDefault() {

        runner
            .run(context -> assertThat(context.getBean(HttpClientPort.class)).isInstanceOf(RestClientHttpClient.class));
    }

    @Test
    void shouldBindPerServiceBaseUrl() {

        runner.withPropertyValues(BASE_URL_PROPERTY)
            .run(context -> assertThat(context.getBean(HttpClientProperties.class).baseUrls()).containsEntry(SERVICE,
                List.of(BASE_URL)));
    }

    @Test
    void shouldBindEveryBaseUrlWhenTheServiceListsSeveral() {

        final String secondUrl = "https://billing-2.internal";

        runner.withPropertyValues(BASE_URL_PROPERTY, SERVICE_PREFIX + ".base-urls[0]=" + secondUrl)
            .run(context -> assertThat(context.getBean(HttpClientProperties.class).baseUrls()).containsEntry(SERVICE,
                List.of(BASE_URL, secondUrl)));
    }

    @Test
    void shouldBuildCleartextAndSecureFactoriesFromBootBuilderWhenItCreatesJdkFactories() {

        final AtomicInteger built = new AtomicInteger();

        runner
            .withBean(ClientHttpRequestFactoryBuilder.class,
                () -> ClientHttpRequestFactoryBuilder.jdk().withCustomizer(factory -> built.incrementAndGet()))
            .run(context -> context.getBean(HttpClientPort.class));

        assertThat(built).hasValue(2);
    }

    @Test
    void shouldBuildOneFactoryFromBootBuilderWhenItSpeaksHttp11OnCleartext() {

        final AtomicInteger built = new AtomicInteger();

        runner
            .withBean(ClientHttpRequestFactoryBuilder.class,
                () -> ClientHttpRequestFactoryBuilder.simple().withCustomizer(factory -> built.incrementAndGet()))
            .run(context -> context.getBean(HttpClientPort.class));

        assertThat(built).hasValue(1);
    }

    @Test
    void shouldBuildServiceFactoryWithConfiguredTimeoutsWhenServiceSetsThem() {

        final List<HttpClientSettings> built = new ArrayList<>();

        runner.withBean(ClientHttpRequestFactoryBuilder.class, () -> recordingBuilder(built))
            .withPropertyValues(SERVICE_PREFIX + ".connect-timeout=" + CONFIGURED_CONNECT,
                SERVICE_PREFIX + ".read-timeout=" + CONFIGURED_READ)
            .run(context -> context.getBean(HttpClientPort.class));

        assertThat(built).extracting(HttpClientSettings::connectTimeout, HttpClientSettings::readTimeout)
            .containsExactly(tuple(null, null), tuple(CONFIGURED_CONNECT, CONFIGURED_READ));
    }

    @Test
    void shouldBuildServiceFactoryWithDefaultTimeoutsWhenServiceSetsOnlyItsAddress() {

        final List<HttpClientSettings> built = new ArrayList<>();

        runner.withBean(ClientHttpRequestFactoryBuilder.class, () -> recordingBuilder(built))
            .withPropertyValues(BASE_URL_PROPERTY)
            .run(context -> context.getBean(HttpClientPort.class));

        assertThat(built).extracting(HttpClientSettings::connectTimeout, HttpClientSettings::readTimeout)
            .containsExactly(tuple(null, null), tuple(DEFAULT_CONNECT, DEFAULT_READ));
    }

    @Test
    void shouldCallThroughCustomizerRequestFactoryWhenServiceHasNoEntry() {

        runner.withBean(RestClientCustomizer.class, () -> builder -> builder.requestFactory(refusingFactory()))
            .run(context -> assertThatThrownBy(() -> sendInvoice(context.getBean(HttpClientPort.class)))
                .hasRootCauseMessage(REFUSAL + BASE_URL + INVOICES));
    }

    @Test
    void shouldCallThroughCustomizerRequestFactoryWhenServiceHasOwnTimeouts() {

        runner.withBean(RestClientCustomizer.class, () -> builder -> builder.requestFactory(refusingFactory()))
            .withPropertyValues(BASE_URL_PROPERTY)
            .run(context -> assertThatThrownBy(() -> sendInvoice(context.getBean(HttpClientPort.class)))
                .hasRootCauseMessage(REFUSAL + BASE_URL + INVOICES));
    }

    @Test
    void shouldBackOffWhenApplicationDeclaresOwnClient() {

        runner.withUserConfiguration(CustomClientConfig.class)
            .run(context -> assertThat(context).hasSingleBean(HttpClientPort.class).hasBean("customClient"));
    }

    @Test
    void shouldNotRegisterClientWhenNoRestClientBuilderAvailable() {

        new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(HttpClientAutoConfig.class))
            .run(context -> assertThat(context).hasNotFailed().doesNotHaveBean(HttpClientPort.class));
    }

    private static void sendInvoice(final HttpClientPort client) {

        client.send(HttpRequest.of(HttpMethod.GET, SERVICE, INVOICES, null), String.class);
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

    @Configuration
    static class CustomClientConfig {

        @Bean
        HttpClientPort customClient() {

            return new NoOpClient();
        }
    }

    private static final class NoOpClient implements HttpClientPort {

        @Override
        public <T> HttpResponse<T> send(final HttpRequest request, final Class<T> responseType) {

            return HttpResponse.of(0, null);
        }
    }
}
