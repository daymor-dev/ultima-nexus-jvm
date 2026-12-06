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
import java.util.Map;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.http.client.HttpClientSettings;
import org.springframework.boot.http.client.reactive.ClientHttpConnectorBuilder;
import org.springframework.boot.webclient.WebClientCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.http.client.reactive.ClientHttpConnector;
import org.springframework.web.reactive.function.client.WebClient;

import dev.daymor.ultimanexus.jvm.application.contract.discovery.ReactiveServiceResolverPort;
import dev.daymor.ultimanexus.jvm.application.contract.http.ReactiveHttpClientPort;
import dev.daymor.ultimanexus.jvm.infrastructure.http.webclient.SchemeRoutingClientHttpConnector;
import dev.daymor.ultimanexus.jvm.infrastructure.http.webclient.WebClientBuilders;
import dev.daymor.ultimanexus.jvm.infrastructure.http.webclient.WebClientHttpClient;
import dev.daymor.ultimanexus.jvm.infrastructure.http.webclient.WebClientSetup;

/**
 * Spring Boot auto-configuration that wires the framework's reactive
 * outbound HTTP client.
 *
 * <p>
 * The reactive peer of {@link HttpClientAutoConfig}. Registers the
 * {@link WebClient}-backed client as the default
 * {@link ReactiveHttpClientPort} so a generated reactive output adapter has
 * a client to inject, sending each call to the instance the active
 * {@link ReactiveServiceResolverPort} chooses.
 * </p>
 *
 * <p>
 * The client is built the way Spring Boot builds its own
 * {@link WebClient.Builder}, in layers — see {@link WebClientBuilders} and
 * {@link WebClientSetup}, which the framework's other reactive clients (the
 * webhook dispatcher) are built from as well. It
 * starts from the framework's connector: the {@link ClientHttpConnector} Boot
 * registered, or else one the {@link ClientHttpConnectorBuilder} creates from
 * the {@link HttpClientSettings} ({@code spring.http.clients.*}). A service
 * configured under {@code ultima-nexus.http.services.<name>} gets a connector
 * of its own, created by the same builder from the same settings with that
 * service's {@code connect-timeout} and {@code read-timeout} (2 and 30
 * seconds unless set), so one slow downstream cannot hold a caller for
 * longer than its own budget. Every {@link WebClientCustomizer} bean is then
 * applied, in order — Boot's codecs and observation, and the application's
 * own — so an application customizer that sets an exchange function or
 * another connector has the last word.
 * </p>
 *
 * <p>
 * Boot's customizer that applies its shared connector is the one exception:
 * this configuration already starts from that connector, and applying it
 * again after a service's connector would discard the service's timeouts.
 * </p>
 *
 * <p>
 * When the connector builder creates JDK {@code HttpClient} connectors — the
 * fallback when Reactor Netty is not on the classpath — a cleartext
 * {@code http://} call is sent over HTTP/1.1 instead of attempting the
 * deprecated {@code h2c} upgrade, while an {@code https://} call keeps
 * HTTP/2 — see {@link SchemeRoutingClientHttpConnector}. A registered
 * connector that is not a JDK one is kept as it is, and other
 * {@code WebClient}s in the application are not affected.
 * </p>
 *
 * <p>
 * Guarded on {@link WebClient} being present rather than on the application
 * being reactive: a servlet application that pulls in the reactive client
 * deliberately — to make a non-blocking outbound call from otherwise
 * blocking code — should still get the bean.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    HttpClientAutoConfig
 * @since  0.9.0
 */
@AutoConfiguration
@ConditionalOnClass({
    WebClient.class, WebClientCustomizer.class, WebClientHttpClient.class
})
@EnableConfigurationProperties(HttpClientProperties.class)
public class ReactiveHttpClientAutoConfig {

    /**
     * Registers the default {@link WebClient}-backed reactive HTTP client.
     *
     * @param  serviceResolver  resolves a logical service name to a live
     *                          instance without blocking.
     * @param  connectorBuilder the connector builder Spring Boot configured,
     *                          when one is registered.
     * @param  connector        the connector Spring Boot registered, when
     *                          one is.
     * @param  settings         the HTTP client settings Spring Boot
     *                          configured, when registered.
     * @param  customizers      every {@link WebClientCustomizer} bean,
     *                          applied last in {@code @Order} order.
     * @param  beanFactory      the factory whose class loader detects the
     *                          connector builder when none is registered, and
     *                          which identifies Boot's connector customizer.
     * @param  properties       the bound {@code ultima-nexus.http.*}
     *                          properties carrying each service's timeouts.
     * @return                  the default reactive HTTP client port.
     */
    @Bean
    @ConditionalOnMissingBean
    public ReactiveHttpClientPort ultimaNexusReactiveHttpClient(
        final ReactiveServiceResolverPort serviceResolver,
        final ObjectProvider<ClientHttpConnectorBuilder<?>> connectorBuilder,
        final ObjectProvider<ClientHttpConnector> connector, final ObjectProvider<HttpClientSettings> settings,
        final ObjectProvider<WebClientCustomizer> customizers, final ConfigurableListableBeanFactory beanFactory,
        final HttpClientProperties properties) {

        final WebClientSetup setup
            = WebClientSetup.resolve(connectorBuilder, connector, settings, customizers, beanFactory);
        return new WebClientHttpClient(setup.sharedBuilder(), serviceResolver, serviceBuilders(properties, setup));
    }

    private static Map<String, WebClient.Builder> serviceBuilders(
        final HttpClientProperties properties, final WebClientSetup setup) {

        final Map<String, WebClient.Builder> builders = new LinkedHashMap<>();
        properties.services()
            .forEach((service, details) -> builders.put(service,
                setup.builder(details.connectTimeout(), details.readTimeout())));
        return builders;
    }
}
