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

package dev.daymor.ultimanexus.jvm.example.spring.transport.webhooks;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.context.annotation.Import;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.client.RestTestClient;

import dev.daymor.ultimanexus.jvm.application.contract.webhook.SignedPayload;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.StandardWebhookSigner;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookSecret;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookSignature;
import dev.daymor.ultimanexus.jvm.example.spring.transport.webhooks.persistence.OrderRepository;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * End-to-end functional test for the generated managed-webhook registry and
 * its delivery pipeline.
 *
 * <p>
 * Registers a real local endpoint, changes an order, and waits for the signed
 * POST to arrive. Verifying the received signature with the returned secret is
 * the point of the test: it proves what a consumer will actually be able to
 * do, rather than only that a row was written.
 * </p>
 *
 * <p>
 * Every test cleans up the rows it created. The context is shared across the
 * class, so a row left behind would shift a later test's counts.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@Import(PostgresContainerTestConfig.class)
@AutoConfigureRestTestClient
// The framework's filter chain is on by default and ends in anyRequest().authenticated().
// Nothing in this application is secured, so there is no rule for it to enforce and leaving it
// on would serve every endpoint behind a credential this test has none of.
// The receiver is a plain-HTTP server on the loopback, which the default endpoint policy refuses.
@TestPropertySource(properties = {
    "ultima-nexus.security.filter-chain.enabled=false", "ultima-nexus.webhook.endpoint.allowed-schemes=http,https",
    "ultima-nexus.webhook.endpoint.allow-private-addresses=true"
})
@ActiveProfiles("test")
class OrderWebhookFT {

    /** The base path the {@code Order} entity is exposed at. */
    private static final String ORDERS = "/api/orders";

    /** The path the subscription registry is served at. */
    private static final String SUBSCRIPTIONS = "/api/orders/webhooks/subscriptions";

    /** The identifier field, in request bodies and responses. */
    private static final String ID_FIELD = "id";

    /** The order's business reference. */
    private static final String REFERENCE = "ORD-1";

    /** The path the local endpoint receives deliveries on. */
    private static final String HOOKS_PATH = "/hooks";

    /** The status the local endpoint answers an accepted delivery with. */
    private static final int ACCEPTED_STATUS = 200;

    /** How long a delivery may take to arrive before the wait fails. */
    private static final Duration DELIVERY_TIMEOUT = Duration.ofSeconds(30);

    /** The deliveries the local endpoint has received. */
    private static final List<ReceivedDelivery> RECEIVED = new CopyOnWriteArrayList<>();

    /** The local endpoint deliveries are POSTed to. */
    private static HttpServer receiver;

    /** The client the API is driven through. */
    @Autowired
    private RestTestClient client;

    /** The repository the created rows are cleaned up through. */
    @Autowired
    private OrderRepository orders;

    @BeforeAll
    static void startReceiver() throws IOException {

        receiver = HttpServer.create(new InetSocketAddress(0), 0);
        receiver.createContext(HOOKS_PATH, OrderWebhookFT::record);
        receiver.start();
    }

    @AfterAll
    static void stopReceiver() {

        receiver.stop(0);
    }

    @Test
    void shouldReturnTheSigningSecretOnceWhenRegistering() {

        final Map<String, Object> registration = register();

        // The secret appears in this response and nowhere else, so the consumer must store it now.
        assertThat(secretOf(registration)).startsWith(StandardWebhookSigner.SECRET_PREFIX);
        deleteSubscription(subscriptionIdOf(registration));
    }

    @Test
    void shouldReturnTheNewSecretOnceWhenRotating() {

        final Map<String, Object> registration = register();
        final String subscriptionId = subscriptionIdOf(registration);

        final WebhookSecret rotated = client.post()
            .uri(SUBSCRIPTIONS + "/" + subscriptionId + "/rotate-secret")
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody(WebhookSecret.class)
            .returnResult()
            .getResponseBody();

        // The rotation's answer is the only time the new secret is disclosed, so the consumer must read it from here.
        assertThat(rotated).isNotNull();
        assertThat(rotated.secret()).startsWith(StandardWebhookSigner.SECRET_PREFIX)
            .isNotEqualTo(secretOf(registration));
        final String reread = client.get()
            .uri(SUBSCRIPTIONS + "/" + subscriptionId)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody(String.class)
            .returnResult()
            .getResponseBody();
        assertThat(reread).isNotNull().doesNotContain(rotated.secret());
        deleteSubscription(subscriptionId);
    }

    @Test
    void shouldDeliverTheEventToTheRegisteredEndpointWhenAnOrderIsCreated() {

        RECEIVED.clear();
        final Map<String, Object> registration = register();
        final String orderId = createOrder();

        await().atMost(DELIVERY_TIMEOUT).until(() -> !RECEIVED.isEmpty());

        assertThat(RECEIVED.getFirst().body()).contains(REFERENCE);
        deleteOrder(orderId);
        deleteSubscription(subscriptionIdOf(registration));
    }

    @Test
    void shouldSignTheDeliverySoTheConsumerCanVerifyItWhenDelivered() {

        RECEIVED.clear();
        final Map<String, Object> registration = register();
        final String secret = secretOf(registration);
        final String orderId = createOrder();

        await().atMost(DELIVERY_TIMEOUT).until(() -> !RECEIVED.isEmpty());

        final ReceivedDelivery delivery = RECEIVED.getFirst();
        final SignedPayload payload = new SignedPayload(delivery.id(), delivery.timestamp(), delivery.body());
        // Verifying with the returned secret is what proves the consumer can distinguish a genuine delivery from a
        // forged one; asserting only that a POST arrived would pass against an unsigned send.
        assertThat(StandardWebhookSigner.verify(payload, delivery.signature(), secret)).isTrue();

        deleteOrder(orderId);
        deleteSubscription(subscriptionIdOf(registration));
    }

    @Test
    void shouldRejectTheSignatureWhenTheBodyIsTamperedWith() {

        RECEIVED.clear();
        final Map<String, Object> registration = register();
        final String secret = secretOf(registration);
        final String orderId = createOrder();

        await().atMost(DELIVERY_TIMEOUT).until(() -> !RECEIVED.isEmpty());

        final ReceivedDelivery delivery = RECEIVED.getFirst();
        final SignedPayload tampered
            = new SignedPayload(delivery.id(), delivery.timestamp(), delivery.body() + "tampered");
        assertThat(StandardWebhookSigner.verify(tampered, delivery.signature(), secret)).isFalse();

        deleteOrder(orderId);
        deleteSubscription(subscriptionIdOf(registration));
    }

    @Test
    void shouldRecordTheDeliveryAsQueryableWhenDelivered() {

        RECEIVED.clear();
        final Map<String, Object> registration = register();
        final String subscriptionId = subscriptionIdOf(registration);
        final String orderId = createOrder();

        await().atMost(DELIVERY_TIMEOUT).until(() -> !RECEIVED.isEmpty());

        final List<Map<String, Object>> deliveries = client.get()
            .uri(SUBSCRIPTIONS + "/" + subscriptionId + "/deliveries")
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody(new ParameterizedTypeReference<List<Map<String, Object>>>() {})
            .returnResult()
            .getResponseBody();

        assertThat(deliveries).isNotNull();
        assertThat(deliveries).isNotEmpty();

        deleteOrder(orderId);
        deleteSubscription(subscriptionId);
    }

    @Test
    void shouldListOnlyTheRegisteredEndpointsWhenListing() {

        final Map<String, Object> registration = register();

        final List<Map<String, Object>> subscriptions = client.get()
            .uri(SUBSCRIPTIONS)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody(new ParameterizedTypeReference<List<Map<String, Object>>>() {})
            .returnResult()
            .getResponseBody();

        assertThat(subscriptions).isNotNull();
        assertThat(subscriptions).hasSize(1);

        deleteSubscription(subscriptionIdOf(registration));
    }

    @Test
    void shouldAnswerNotFoundWhenRevokingAnUnknownSubscription() {

        client.delete().uri(SUBSCRIPTIONS + "/does-not-exist").exchange().expectStatus().isNotFound();
    }

    private Map<String, Object> register() {

        final Map<String, Object> body
            = Map.of("endpoint", endpointUrl(), "eventTypes", List.of("Order.CREATED", "Order.UPDATED"));
        final Map<String,
            Object> registration = client.post()
                .uri(SUBSCRIPTIONS)
                .body(body)
                .exchange()
                .expectStatus()
                .isCreated()
                .expectBody(new ParameterizedTypeReference<Map<String, Object>>() {})
                .returnResult()
                .getResponseBody();
        assertThat(registration).isNotNull();
        return registration;
    }

    private String createOrder() {

        final Map<String,
            Object> created = client.post()
                .uri(ORDERS)
                .body(Map.of("reference", REFERENCE, "status", "new"))
                .exchange()
                .expectStatus()
                .isCreated()
                .expectBody(new ParameterizedTypeReference<Map<String, Object>>() {})
                .returnResult()
                .getResponseBody();
        assertThat(created).isNotNull();
        return String.valueOf(created.get(ID_FIELD));
    }

    private void deleteOrder(final String orderId) {

        orders.deleteById(UUID.fromString(orderId));
    }

    private void deleteSubscription(final String subscriptionId) {

        client.delete().uri(SUBSCRIPTIONS + "/" + subscriptionId).exchange().expectStatus().isNoContent();
    }

    private static String endpointUrl() {

        return "http://127.0.0.1:" + receiver.getAddress().getPort() + HOOKS_PATH;
    }

    @SuppressWarnings("unchecked")
    private static String subscriptionIdOf(final Map<String, Object> registration) {

        return String.valueOf(((Map<String, Object>) registration.get("subscription")).get(ID_FIELD));
    }

    private static String secretOf(final Map<String, Object> registration) {

        return String.valueOf(registration.get("secret"));
    }

    private static void record(final HttpExchange exchange) throws IOException {

        final String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        RECEIVED.add(new ReceivedDelivery(headerOf(exchange, WebhookSignature.ID_HEADER),
            headerOf(exchange, WebhookSignature.TIMESTAMP_HEADER),
            headerOf(exchange, WebhookSignature.SIGNATURE_HEADER), body));
        exchange.sendResponseHeaders(ACCEPTED_STATUS, 0);

        try (OutputStream response = exchange.getResponseBody()) {

            response.flush();
        }
    }

    private static String headerOf(final HttpExchange exchange, final String name) {

        final String value = exchange.getRequestHeaders().getFirst(name);

        if (value == null) {

            return "";
        }
        return value;
    }

    /**
     * One delivery the local endpoint received.
     *
     * @param  id        the event identifier header.
     * @param  timestamp the send-time header.
     * @param  signature the signature header.
     * @param  body      the exact received body.
     * @author           Malcolm Rozé
     * @since            0.9.0
     */
    private record ReceivedDelivery(String id, String timestamp, String signature, String body) {

        // The exact received bytes, so the signature check runs against what was actually transmitted.
    }
}
