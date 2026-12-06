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

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.http.client.ClientHttpRequestFactoryBuilder;
import org.springframework.boot.http.client.HttpClientSettings;
import org.springframework.boot.restclient.RestClientCustomizer;
import org.springframework.boot.restclient.autoconfigure.RestClientAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.core.io.ResourceLoader;
import org.springframework.web.client.RestClient;

import dev.daymor.ultimanexus.jvm.application.contract.discovery.ServiceResolverPort;
import dev.daymor.ultimanexus.jvm.application.contract.http.AfterCommitRunner;
import dev.daymor.ultimanexus.jvm.application.contract.http.HttpClientPort;
import dev.daymor.ultimanexus.jvm.infrastructure.http.factory.RestClientBuilders;
import dev.daymor.ultimanexus.jvm.infrastructure.http.factory.SchemeRoutingRequestFactory;
import dev.daymor.ultimanexus.jvm.infrastructure.http.rest.RestClientHttpClient;

/**
 * Spring Boot auto-configuration that wires the framework's outbound
 * HTTP client.
 *
 * <p>
 * Registers the {@link RestClient}-backed {@link RestClientHttpClient} as
 * the default {@link HttpClientPort} so a generated output adapter built
 * through {@code @CallHttp} has a client to inject. The bean is conditional
 * on the absence of an application-supplied client, so an alternative
 * backend (a JDK {@code HttpClient}, OkHttp, a reactive {@code WebClient})
 * or a custom implementation transparently takes over by declaring its own
 * {@code HttpClientPort}. Where each call is sent is decided by the active
 * {@link ServiceResolverPort}, so the same client targets statically
 * configured addresses or registry-discovered instances unchanged.
 * </p>
 *
 * <p>
 * The client is registered only when Spring Boot's RestClient support is
 * active, which it signals by registering a {@link RestClient.Builder} bean:
 * Spring Boot 4.1 stopped auto-configuring that builder unless the RestClient
 * support is on the classpath, and never does in a reactive web application,
 * so such an application simply gets no blocking HTTP client rather than a
 * failed context.
 * </p>
 *
 * <p>
 * The client is built the way Spring Boot builds its own builder, in three
 * layers — see {@link RestClientBuilders}. Its requests are created through
 * the {@link ClientHttpRequestFactoryBuilder} and {@link HttpClientSettings}
 * Spring Boot configured ({@code spring.http.clients.*}), so timeouts, SSL
 * bundles and redirects apply; a service configured under
 * {@code ultima-nexus.http.services.<name>} gets a request factory of its own
 * with that service's {@code connect-timeout} and {@code read-timeout} (2 and
 * 30 seconds unless set), so one slow downstream cannot hold a caller for
 * longer than its own budget. Every {@link RestClientCustomizer} bean is then
 * applied, in order, so the application's own customization — a bound
 * {@code MockRestServiceServer}, an interceptor, another request factory —
 * has the last word. When the factory builder creates JDK {@code HttpClient}
 * factories, a cleartext {@code http://} call is sent over HTTP/1.1 instead
 * of attempting the deprecated {@code h2c} upgrade, while an
 * {@code https://} call keeps HTTP/2 — see
 * {@link SchemeRoutingRequestFactory}.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    HttpClientProperties
 * @since  0.9.0
 */
@AutoConfiguration(after = RestClientAutoConfiguration.class)
@ConditionalOnClass(RestClient.class)
@EnableConfigurationProperties(HttpClientProperties.class)
public class HttpClientAutoConfig {

    /**
     * Registers the default {@link RestClient}-backed HTTP client, sending
     * each call to the instance the active resolver chooses.
     *
     * @param  serviceResolver resolves a logical service name to a live
     *                         instance.
     * @param  factoryBuilder  the request-factory builder Spring Boot
     *                         configured, when one is registered.
     * @param  settings        the HTTP client settings Spring Boot
     *                         configured, when registered.
     * @param  customizers     every {@link RestClientCustomizer} bean,
     *                         applied last in {@code @Order} order.
     * @param  resourceLoader  the loader whose class loader detects the
     *                         request-factory builder when none is
     *                         registered.
     * @param  properties      the bound {@code ultima-nexus.http.*}
     *                         properties carrying each service's timeouts.
     * @return                 the default HTTP client port.
     */
    @Bean
    @ConditionalOnBean(RestClient.Builder.class)
    @ConditionalOnMissingBean
    public HttpClientPort ultimaNexusHttpClient(
        final ServiceResolverPort serviceResolver,
        final ObjectProvider<ClientHttpRequestFactoryBuilder<?>> factoryBuilder,
        final ObjectProvider<HttpClientSettings> settings, final ObjectProvider<RestClientCustomizer> customizers,
        final ResourceLoader resourceLoader, final HttpClientProperties properties) {

        final @Nullable ClassLoader classLoader = resourceLoader.getClassLoader();
        final ClientHttpRequestFactoryBuilder<?> requestFactoryBuilder
            = factoryBuilder.getIfAvailable(() -> ClientHttpRequestFactoryBuilder.detect(classLoader));
        final HttpClientSettings bootSettings = settings.getIfAvailable(HttpClientSettings::defaults);
        final List<RestClientCustomizer> ordered = customizers.orderedStream().toList();
        return new RestClientHttpClient(RestClientBuilders.create(requestFactoryBuilder, bootSettings, ordered),
            serviceResolver, serviceBuilders(properties, requestFactoryBuilder, bootSettings, ordered));
    }

    /**
     * Registers the default {@link AfterCommitRunner} that defers a
     * store-keeping HTTP call to after the persisted write commits.
     *
     * @return the default after-commit runner.
     */
    @Bean
    @ConditionalOnMissingBean
    public AfterCommitRunner ultimaNexusAfterCommitRunner() {

        return new SpringAfterCommitRunner();
    }

    private static Map<String, RestClient.Builder> serviceBuilders(
        final HttpClientProperties properties, final ClientHttpRequestFactoryBuilder<?> factoryBuilder,
        final HttpClientSettings bootSettings, final List<RestClientCustomizer> customizers) {

        final Map<String, RestClient.Builder> builders = new LinkedHashMap<>();
        properties.services()
            .forEach((service, details) -> builders.put(service, RestClientBuilders.create(factoryBuilder,
                bootSettings.withTimeouts(details.connectTimeout(), details.readTimeout()), customizers)));
        return builders;
    }
}
