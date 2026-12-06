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

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.http.client.HttpClientSettings;
import org.springframework.boot.http.client.HttpRedirects;
import org.springframework.boot.restclient.RestClientCustomizer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.http.client.ClientHttpRequestFactory;
import tools.jackson.databind.ObjectMapper;

import dev.daymor.ultimanexus.jvm.application.contract.webhook.EntityRef;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookDeliveryPort;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookDispatchPort;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookDispatchResult;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookEndpointPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookEvent;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookSubscription;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookSubscriptionPort;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.webhook.WebhookEventBridge;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.webhook.WebhookSubscribableTypes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.mock;

/**
 * Boot-context test proving the blocking webhook dispatcher's client is built
 * like the framework's other blocking HTTP clients — from the HTTP client
 * settings Spring Boot configured, then customized by every
 * {@link RestClientCustomizer} — driven against a loopback server standing in
 * for the subscriber, and that the event bridge is wired only for an
 * application that declares subscribable entities.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class WebhookAutoConfigTest {

    /** The path the subscriber is registered on, which redirects. */
    private static final String HOOK_PATH = "/hooks";

    /** The path the subscriber redirects deliveries to. */
    private static final String MOVED_PATH = "/moved";

    /** The path that records the probe header of each delivery it receives. */
    private static final String PROBED_PATH = "/probed";

    /** The header an application interceptor stamps on each delivery. */
    private static final String PROBE_HEADER = "X-Probe";

    /** The value an application interceptor stamps on each delivery. */
    private static final String PROBE_VALUE = "intercepted";

    /** The value recorded when a delivery carries no probe header. */
    private static final String NO_PROBE = "none";

    /** The label the request factory an application customizer sets refuses with. */
    private static final String CUSTOMIZED = "customized ";

    /** The entity type the delivered event concerns, which the application offers as webhooks. */
    private static final String ENTITY_TYPE = "Order";

    /** The type of the delivered event, which the subscription accepts. */
    private static final String EVENT_TYPE = "order.created";

    /** The status the subscriber redirects a delivery with. */
    private static final int STATUS_FOUND = 302;

    /** The status the subscriber answers an accepted delivery with. */
    private static final int STATUS_NO_CONTENT = 204;

    /** The response length announcing an answer without a body. */
    private static final long NO_BODY = -1L;

    /** The probe header of the last delivery the probed path received. */
    private final AtomicReference<String> probe = new AtomicReference<>(NO_PROBE);

    /** Boot-context runner with the webhook support and dispatcher wiring. */
    private final ApplicationContextRunner runner
        = new ApplicationContextRunner().withBean(ObjectMapper.class, ObjectMapper::new)
            .withPropertyValues("ultima-nexus.webhook.endpoint.allowed-schemes=http,https",
                "ultima-nexus.webhook.endpoint.allow-private-addresses=true")
            .withConfiguration(AutoConfigurations.of(WebhookSupportAutoConfig.class, WebhookAutoConfig.class));

    /** The loopback server standing in for the subscriber. */
    private HttpServer server;

    @BeforeEach
    void startServer() throws IOException {

        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext(HOOK_PATH, WebhookAutoConfigTest::redirect);
        server.createContext(MOVED_PATH, exchange -> answer(exchange, STATUS_NO_CONTENT));
        server.createContext(PROBED_PATH, this::recordProbe);
        server.start();
    }

    @AfterEach
    void stopServer() {

        server.stop(0);
    }

    // A redirect moves the request to a location nothing has checked, so the policy, not Boot's client settings,
    // decides whether one is followed.
    @Test
    void shouldNotFollowRedirectEvenWhenBootSettingsFollowRedirects() {

        withStores().withBean(HttpClientSettings.class, WebhookAutoConfigTest::followingSettings)
            .run(context -> assertThat(deliver(context.getBean(WebhookDispatchPort.class), HOOK_PATH).accepted())
                .isFalse());
    }

    @Test
    void shouldFollowRedirectWhenThePolicyAllowsRedirects() {

        withStores().withPropertyValues("ultima-nexus.webhook.endpoint.follow-redirects=true")
            .run(context -> assertThat(deliver(context.getBean(WebhookDispatchPort.class), HOOK_PATH).statusCode())
                .isEqualTo(STATUS_NO_CONTENT));
    }

    @Test
    void shouldCallThroughCustomizerRequestFactoryWhenApplicationRegistersOne() {

        withStores().withBean(RestClientCustomizer.class, WebhookAutoConfigTest::refusingCustomizer)
            .run(context -> assertThat(deliver(context.getBean(WebhookDispatchPort.class), HOOK_PATH).detail())
                .contains(CUSTOMIZED + endpoint(HOOK_PATH)));
    }

    @Test
    void shouldApplyCustomizerInterceptorWhenApplicationRegistersOne() {

        withStores().withBean(RestClientCustomizer.class, WebhookAutoConfigTest::probingCustomizer)
            .run(context -> deliver(context.getBean(WebhookDispatchPort.class), PROBED_PATH));

        assertThat(probe.get()).isEqualTo(PROBE_VALUE);
    }

    @Test
    void shouldWireTheEventBridgeWhenTheApplicationDeclaresSubscribableTypes() {

        withStores().withBean(WebhookSubscribableTypes.class, () -> new WebhookSubscribableTypes(Set.of(ENTITY_TYPE)))
            .run(context -> assertThat(context).hasSingleBean(WebhookEventBridge.class));
    }

    @Test
    void shouldLeaveTheEventBridgeOutWhenNoEntityIsSubscribable() {

        withStores().run(context -> assertThat(context).doesNotHaveBean(WebhookEventBridge.class));
    }

    @Test
    void shouldPublishTheStrictEndpointPolicyByDefault() {

        new ApplicationContextRunner().withBean(ObjectMapper.class, ObjectMapper::new)
            .withConfiguration(AutoConfigurations.of(WebhookSupportAutoConfig.class))
            .run(context -> {

                final WebhookEndpointPolicy policy = context.getBean(WebhookEndpointPolicy.class);

                assertThat(policy.allowedSchemes()).containsExactly("https");
                assertThat(policy.allowsPrivateAddresses()).isFalse();
                assertThat(policy.followRedirects()).isFalse();
            });
    }

    @Test
    void shouldLeaveTheDispatcherOutWhenNoBlockingStoreIsPresent() {

        runner.run(context -> assertThat(context).doesNotHaveBean(WebhookDispatchPort.class));
    }

    private ApplicationContextRunner withStores() {

        return runner.withBean(WebhookSubscriptionPort.class, () -> mock(WebhookSubscriptionPort.class))
            .withBean(WebhookDeliveryPort.class, () -> mock(WebhookDeliveryPort.class));
    }

    private static HttpClientSettings followingSettings() {

        return HttpClientSettings.defaults().withRedirects(HttpRedirects.FOLLOW);
    }

    private static RestClientCustomizer refusingCustomizer() {

        final ClientHttpRequestFactory refusing = (uri, method) -> {

            throw new IOException(CUSTOMIZED + uri);
        };
        return builder -> builder.requestFactory(refusing);
    }

    private static RestClientCustomizer probingCustomizer() {

        return builder -> builder.requestInterceptor((request, body, execution) -> {

            request.getHeaders().add(PROBE_HEADER, PROBE_VALUE);
            return execution.execute(request, body);
        });
    }

    private URI endpoint(final String path) {

        return URI.create("http://" + server.getAddress().getHostString() + ":" + server.getAddress().getPort() + path);
    }

    private WebhookDispatchResult deliver(final WebhookDispatchPort dispatcher, final String path) {

        return dispatcher.dispatch(WebhookSubscription.of("sub_1", endpoint(path), List.of(EVENT_TYPE), null),
            WebhookEvent.of("evt_1", EVENT_TYPE, EntityRef.of(ENTITY_TYPE, "42"), "{}"), "secret");
    }

    private void recordProbe(final HttpExchange exchange) throws IOException {

        probe.set(Objects.requireNonNullElse(exchange.getRequestHeaders().getFirst(PROBE_HEADER), NO_PROBE));
        answer(exchange, STATUS_NO_CONTENT);
    }

    private static void redirect(final HttpExchange exchange) throws IOException {

        exchange.getResponseHeaders().add("Location", MOVED_PATH);
        answer(exchange, STATUS_FOUND);
    }

    private static void answer(final HttpExchange exchange, final int status) throws IOException {

        try (exchange) {

            exchange.getRequestBody().readAllBytes();
            exchange.sendResponseHeaders(status, NO_BODY);
        }
    }
}
