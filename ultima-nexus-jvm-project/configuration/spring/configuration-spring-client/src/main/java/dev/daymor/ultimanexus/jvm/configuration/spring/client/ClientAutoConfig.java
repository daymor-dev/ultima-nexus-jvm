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

import java.net.http.HttpClient;
import java.util.ArrayList;
import java.util.List;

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
import org.springframework.core.annotation.AnnotationAwareOrderComparator;
import org.springframework.core.io.ResourceLoader;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.ObjectMapper;

import dev.daymor.ultimanexus.jvm.application.contract.client.ClientCodec;
import dev.daymor.ultimanexus.jvm.application.contract.client.ClientMiddleware;
import dev.daymor.ultimanexus.jvm.application.contract.client.ClientStreamTransport;
import dev.daymor.ultimanexus.jvm.application.contract.client.ClientTransport;
import dev.daymor.ultimanexus.jvm.infrastructure.client.jdk.JdkHttpClientStreamTransport;
import dev.daymor.ultimanexus.jvm.infrastructure.client.rest.RestClientTransport;
import dev.daymor.ultimanexus.jvm.infrastructure.http.factory.RestClientBuilders;
import dev.daymor.ultimanexus.jvm.infrastructure.http.factory.SchemeRoutingRequestFactory;

/**
 * Spring Boot auto-configuration that wires the framework's generated typed
 * clients.
 *
 * <p>
 * Registers the {@link RestClient}-backed {@link RestClientTransport} as the
 * default {@link ClientTransport} so a generated client has a transport to
 * inject in the fullstack-monorepo topology. Every {@link ClientMiddleware}
 * bean in the context is composed — in {@code @Order} order — around that
 * transport, so cross-cutting concerns (authentication, API-version stamping,
 * trace propagation) apply to every generated call without touching generated
 * code. The transport is conditional on the absence of an application-supplied
 * one, so an alternative (the JDK transport, or a custom implementation)
 * transparently takes over by declaring its own {@link ClientTransport}; the
 * {@code ultima-nexus.client.*} properties supply each logical service's base
 * URL.
 * </p>
 *
 * <p>
 * The transport is registered only when Spring Boot's RestClient support is
 * active, which it signals by registering a {@link RestClient.Builder} bean,
 * so an application that generates no typed client — and therefore does not
 * pull the RestClient support — simply gets no transport rather than a failed
 * context.
 * </p>
 *
 * <p>
 * The transport's clients are built the way Spring Boot builds its own
 * builder, in layers — see {@link RestClientBuilders}. Their requests are
 * created through the {@link ClientHttpRequestFactoryBuilder} and
 * {@link HttpClientSettings} Spring Boot configured
 * ({@code spring.http.clients.*}), so timeouts, SSL bundles and redirects
 * apply, and every {@link RestClientCustomizer} bean is applied last, so the
 * application's own customization wins. When the factory builder creates JDK
 * {@link HttpClient} factories, a cleartext {@code http://} call is sent over
 * HTTP/1.1 instead of attempting the deprecated {@code h2c} upgrade, while an
 * {@code https://} call keeps HTTP/2 — see
 * {@link SchemeRoutingRequestFactory}.
 * </p>
 *
 * <p>
 * Each service configured under {@code ultima-nexus.client.services.<name>} is
 * called with its own {@code connect-timeout} and {@code read-timeout} (2 and
 * 30 seconds unless set): the request/response transport builds that
 * service's client on a request factory from the same builder and settings
 * with those timeouts, and the streaming transport opens the service's change feed
 * through a JDK client with that connect timeout.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    ClientProperties
 * @since  0.9.0
 */
@AutoConfiguration(after = RestClientAutoConfiguration.class)
@ConditionalOnClass(RestClient.class)
@EnableConfigurationProperties(ClientProperties.class)
public class ClientAutoConfig {

    /**
     * Registers the default {@link RestClient}-backed transport over the
     * configured per-service base URLs, wrapped with the ordered middleware
     * chain.
     *
     * @param  codec          the codec response bodies are decoded through.
     * @param  properties     the bound {@code ultima-nexus.client.*}
     *                        properties.
     * @param  middlewares    every {@link ClientMiddleware} bean, applied in
     *                        {@code @Order} order.
     * @param  factoryBuilder the request-factory builder Spring Boot
     *                        configured, when one is registered.
     * @param  settings       the HTTP client settings Spring Boot configured,
     *                        when registered.
     * @param  customizers    every {@link RestClientCustomizer} bean, applied
     *                        last in {@code @Order} order.
     * @param  resourceLoader the loader whose class loader detects the
     *                        request-factory builder when none is registered.
     * @return                the default client transport.
     */
    @Bean
    @ConditionalOnBean(RestClient.Builder.class)
    @ConditionalOnMissingBean
    public ClientTransport ultimaNexusClientTransport(
        final ClientCodec codec, final ClientProperties properties, final List<ClientMiddleware> middlewares,
        final ObjectProvider<ClientHttpRequestFactoryBuilder<?>> factoryBuilder,
        final ObjectProvider<HttpClientSettings> settings, final ObjectProvider<RestClientCustomizer> customizers,
        final ResourceLoader resourceLoader) {

        final @Nullable ClassLoader classLoader = resourceLoader.getClassLoader();
        final ClientHttpRequestFactoryBuilder<?> requestFactoryBuilder
            = factoryBuilder.getIfAvailable(() -> ClientHttpRequestFactoryBuilder.detect(classLoader));
        final HttpClientSettings bootSettings = settings.getIfAvailable(HttpClientSettings::defaults);
        final List<RestClientCustomizer> ordered = customizers.orderedStream().toList();
        final ClientTransport base = new RestClientTransport(
            RestClientBuilders.create(requestFactoryBuilder, bootSettings, ordered), codec, properties.baseUrls(),
            ClientServiceConnections.builders(properties, requestFactoryBuilder, bootSettings, ordered));
        return applyMiddlewares(base, middlewares);
    }

    /**
     * Registers the default streaming transport a client-bound live frontend
     * consumes a remote change feed through, backed by the JDK
     * {@link HttpClient} — the right fit for a long-lived Server-Sent-Events
     * connection, independent of which request/response transport is chosen.
     *
     * <p>
     * Registered only when the JDK stream transport is on the classpath and the
     * application supplies no streaming transport of its own, so a live
     * client-bound frontend gets a stream transport to inject while an
     * application without one is unaffected. The per-service base URLs are the
     * same {@code ultima-nexus.client.*} map the request/response transport uses,
     * and each service's feed is opened through a client with that service's
     * connect timeout. The read timeout is not applied: a change feed stays open
     * for as long as the frontend listens.
     * </p>
     *
     * <p>
     * The stream transport is a type of its own, never a {@link ClientTransport},
     * so it never competes with the request/response transport for injection.
     * </p>
     *
     * @param  properties the bound {@code ultima-nexus.client.*} properties.
     * @return            the default client streaming transport.
     */
    @Bean
    @ConditionalOnClass(JdkHttpClientStreamTransport.class)
    @ConditionalOnMissingBean
    public ClientStreamTransport ultimaNexusClientStreamTransport(final ClientProperties properties) {

        return new JdkHttpClientStreamTransport(ClientServiceConnections.streamEndpoints(properties));
    }

    /**
     * Registers the default Jackson-backed {@link ClientCodec} over the
     * application's {@link ObjectMapper}, so a transport that serializes its
     * own bodies (the JDK transport) shares the server's wire format.
     *
     * @param  objectMapper the application's Jackson mapper.
     * @return              the default client codec.
     */
    @Bean
    @ConditionalOnBean(ObjectMapper.class)
    @ConditionalOnMissingBean
    public ClientCodec ultimaNexusClientCodec(final ObjectMapper objectMapper) {

        return new JacksonClientCodec(objectMapper);
    }

    private static
        ClientTransport applyMiddlewares(final ClientTransport base, final List<ClientMiddleware> middlewares) {

        if (middlewares.isEmpty()) {

            return base;
        }
        final List<ClientMiddleware> ordered = new ArrayList<>(middlewares);
        AnnotationAwareOrderComparator.sort(ordered);
        ClientTransport transport = base;

        for (int index = ordered.size() - 1; index >= 0; index--) {

            final ClientMiddleware middleware = ordered.get(index);
            final ClientTransport next = transport;
            transport = request -> middleware.intercept(request, next);
        }
        return transport;
    }
}
