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

package dev.daymor.ultimanexus.jvm.example.spring.reactive.webhooks;

import java.util.List;
import java.util.Map;

import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;

import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookSecret;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The invoice and webhook-subscription endpoints of the running application, as the functional tests call them.
 *
 * {@snippet :
 * InvoiceWebhookApi api = new InvoiceWebhookApi(port);
 * Map<String, Object> registration = api.register(receiver.endpointUrl());
 * String invoiceId = api.createInvoice();
 * // ... assert on what the endpoint received
 * api.deleteInvoice(invoiceId);
 * api.deleteSubscription(InvoiceWebhookApi.subscriptionIdOf(registration));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class InvoiceWebhookApi {

    /** The request field naming the endpoint. */
    static final String ENDPOINT_FIELD = "endpoint";

    /** The request field naming the wanted event types. */
    static final String EVENT_TYPES_FIELD = "eventTypes";

    /** The event type of a created invoice. */
    static final String CREATED = "Invoice.CREATED";

    /** The invoice's business reference. */
    static final String REFERENCE = "INV-1";

    /** The base path the {@code Invoice} entity is exposed at. */
    private static final String INVOICES = "/api/invoices";

    /** The path the subscription registry is served at. */
    private static final String SUBSCRIPTIONS = "/api/invoices/webhooks/subscriptions";

    /** Separates a collection path from one member's identifier. */
    private static final String SLASH = "/";

    /** The path, under one subscription, its deliveries are listed at. */
    private static final String DELIVERIES = "/deliveries";

    /** The identifier field, in request bodies and responses. */
    private static final String ID_FIELD = "id";

    /** The reactive HTTP test client bound to the running server. */
    private final WebTestClient client;

    /**
     * Binds the endpoints of the application listening on the given local port.
     *
     * @param port the application's server port.
     */
    InvoiceWebhookApi(final int port) {

        client = WebTestClient.bindToServer().baseUrl("http://localhost:" + port).build();
    }

    /**
     * Registers a subscription to invoice creations and updates.
     *
     * @param  endpoint the URL deliveries are POSTed to.
     * @return          the registration response, holding the subscription and its signing secret.
     */
    Map<String, Object> register(final String endpoint) {

        final Map<String, Object> body
            = Map.of(ENDPOINT_FIELD, endpoint, EVENT_TYPES_FIELD, List.of(CREATED, "Invoice.UPDATED"));
        return postForMap(SUBSCRIPTIONS, body);
    }

    /**
     * Asks to register an endpoint without asserting how the application answers.
     *
     * @param  endpoint the URL to deliver to.
     * @return          the response, for the caller to assert on.
     */
    WebTestClient.ResponseSpec attemptToRegister(final String endpoint) {

        return client.post()
            .uri(SUBSCRIPTIONS)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of(ENDPOINT_FIELD, endpoint, EVENT_TYPES_FIELD, List.of(CREATED)))
            .exchange();
    }

    /**
     * Creates an invoice, which publishes the event the subscriptions are notified of.
     *
     * @return the created invoice's identifier.
     */
    String createInvoice() {

        return String.valueOf(postForMap(INVOICES, Map.of("reference", REFERENCE, "status", "issued")).get(ID_FIELD));
    }

    /**
     * Lists the registered subscriptions.
     *
     * @return the subscriptions.
     */
    List<Map<String, Object>> listSubscriptions() {

        return listAt(SUBSCRIPTIONS);
    }

    /**
     * Lists the deliveries recorded for one subscription.
     *
     * @param  subscriptionId the subscription's identifier.
     * @return                the recorded deliveries.
     */
    List<Map<String, Object>> listDeliveries(final String subscriptionId) {

        return listAt(deliveriesPath(subscriptionId));
    }

    /**
     * Reads the deliveries recorded for one subscription as raw text, whatever the status.
     *
     * @param  subscriptionId the subscription's identifier.
     * @return                the response body, for a failure message.
     */
    String describeDeliveries(final String subscriptionId) {

        return String.valueOf(client.get()
            .uri(deliveriesPath(subscriptionId))
            .exchange()
            .expectBody(String.class)
            .returnResult()
            .getResponseBody());
    }

    /**
     * Rotates a subscription's signing secret.
     *
     * @param  subscriptionId the subscription's identifier.
     * @return                the new signing secret, returned only by this call.
     */
    WebhookSecret rotateSecret(final String subscriptionId) {

        final WebhookSecret rotated = client.post()
            .uri(SUBSCRIPTIONS + SLASH + subscriptionId + "/rotate-secret")
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody(WebhookSecret.class)
            .returnResult()
            .getResponseBody();
        assertThat(rotated).isNotNull();
        return rotated;
    }

    /**
     * Reads one subscription as raw text.
     *
     * @param  subscriptionId the subscription's identifier.
     * @return                the response body.
     */
    String describeSubscription(final String subscriptionId) {

        return String.valueOf(client.get()
            .uri(SUBSCRIPTIONS + SLASH + subscriptionId)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody(String.class)
            .returnResult()
            .getResponseBody());
    }

    /**
     * Revokes a subscription, leaving the expected status to the caller.
     *
     * @param  subscriptionId the subscription's identifier.
     * @return                the response to assert on.
     */
    WebTestClient.ResponseSpec revoke(final String subscriptionId) {

        return client.delete().uri(SUBSCRIPTIONS + SLASH + subscriptionId).exchange();
    }

    /**
     * Revokes a subscription a test registered.
     *
     * @param subscriptionId the subscription's identifier.
     */
    void deleteSubscription(final String subscriptionId) {

        revoke(subscriptionId).expectStatus().isNoContent();
    }

    /**
     * Deletes an invoice a test created.
     *
     * @param invoiceId the invoice's identifier.
     */
    void deleteInvoice(final String invoiceId) {

        client.delete().uri(INVOICES + SLASH + invoiceId).exchange().expectStatus().isNoContent();
    }

    /**
     * Reads the subscription identifier out of a registration response.
     *
     * @param  registration the registration response.
     * @return              the subscription's identifier.
     */
    static String subscriptionIdOf(final Map<String, Object> registration) {

        return String.valueOf(((Map<?, ?>) registration.get("subscription")).get(ID_FIELD));
    }

    /**
     * Reads the signing secret out of a registration response.
     *
     * @param  registration the registration response.
     * @return              the signing secret, returned only on registration.
     */
    static String secretOf(final Map<String, Object> registration) {

        return String.valueOf(registration.get("secret"));
    }

    private List<Map<String, Object>> listAt(final String path) {

        final List<Map<String, Object>> listed = client.get()
            .uri(path)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody(new ParameterizedTypeReference<List<Map<String, Object>>>() {})
            .returnResult()
            .getResponseBody();
        assertThat(listed).isNotNull();
        return listed;
    }

    private Map<String, Object> postForMap(final String path, final Map<String, Object> body) {

        final Map<String,
            Object> created = client.post()
                .uri(path)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(body)
                .exchange()
                .expectStatus()
                .isCreated()
                .expectBody(new ParameterizedTypeReference<Map<String, Object>>() {})
                .returnResult()
                .getResponseBody();
        assertThat(created).isNotNull();
        return created;
    }

    private static String deliveriesPath(final String subscriptionId) {

        return SUBSCRIPTIONS + SLASH + subscriptionId + DELIVERIES;
    }
}
