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

import java.io.IOException;
import java.time.Duration;
import java.util.Map;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import dev.daymor.ultimanexus.jvm.application.contract.webhook.SignedPayload;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.StandardWebhookSigner;
import dev.daymor.ultimanexus.jvm.example.spring.reactive.webhooks.WebhookReceiver.ReceivedDelivery;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.awaitility.Awaitility.await;

/**
 * End-to-end functional test for the generated reactive managed-webhook
 * non-blocking delivery pipeline.
 *
 * <p>
 * Registers a real local endpoint, changes an invoice through the WebFlux
 * surface, and waits for the signed POST to arrive. Verifying the received
 * signature with the returned secret is the point of the test: it proves what
 * a consumer will actually be able to do, rather than only that a row was
 * written. An endpoint that fails first proves the retry path: the delivery is
 * attempted again, with the same event identifier a consumer deduplicates on.
 * </p>
 *
 * <p>
 * Every test cleans up the rows it created. The context is shared with
 * {@link InvoiceWebhookRegistryFT}, so a row left behind would shift a later
 * test's counts.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@Import(PostgresContainerTestConfig.class)
// The framework's filter chain is on by default and ends in anyExchange().authenticated(). Nothing in this
// application is secured, so there is no rule for it to enforce and leaving it on would serve every endpoint
// behind a credential this test has none of. The short initial delay lets the retry path run within the test.
@TestPropertySource(properties = {
    "ultima-nexus.security.filter-chain.enabled=false", "ultima-nexus.webhook.initial-delay=1s",
    "ultima-nexus.webhook.endpoint.allowed-schemes=http,https",
    "ultima-nexus.webhook.endpoint.allow-private-addresses=true"
})
@ActiveProfiles("test")
class InvoiceWebhookDeliveryFT {

    /** The number of attempts a delivery that fails once takes to arrive. */
    private static final int ATTEMPTS_AFTER_ONE_FAILURE = 2;

    /** How long a delivery may take to arrive before the wait fails. */
    private static final Duration DELIVERY_TIMEOUT = Duration.ofSeconds(30);

    /** The local endpoint deliveries are POSTed to. */
    private static WebhookReceiver receiver;

    /** The randomly assigned reactive server port. */
    @LocalServerPort
    private int port;

    /** The application's invoice and subscription endpoints. */
    private InvoiceWebhookApi api;

    @BeforeAll
    static void startReceiver() throws IOException {

        receiver = WebhookReceiver.start();
    }

    @AfterAll
    static void stopReceiver() {

        receiver.stop();
    }

    @BeforeEach
    void bindApi() {

        receiver.reset();
        api = new InvoiceWebhookApi(port);
    }

    @Test
    void shouldDeliverTheEventToTheRegisteredEndpointWhenAnInvoiceIsCreated() {

        final Map<String, Object> registration = api.register(receiver.endpointUrl());
        final String invoiceId = api.createInvoice();

        awaitReceived(registration, 1);

        assertThat(receiver.deliveries().getFirst().body()).contains(InvoiceWebhookApi.REFERENCE);
        api.deleteInvoice(invoiceId);
        api.deleteSubscription(InvoiceWebhookApi.subscriptionIdOf(registration));
    }

    @Test
    void shouldSignTheDeliverySoTheConsumerCanVerifyItWhenDelivered() {

        final Map<String, Object> registration = api.register(receiver.endpointUrl());
        final String secret = InvoiceWebhookApi.secretOf(registration);
        final String invoiceId = api.createInvoice();

        awaitReceived(registration, 1);

        final ReceivedDelivery delivery = receiver.deliveries().getFirst();
        final SignedPayload payload = new SignedPayload(delivery.id(), delivery.timestamp(), delivery.body());
        // Verifying with the returned secret is what proves the consumer can distinguish a genuine delivery from a
        // forged one; asserting only that a POST arrived would pass against an unsigned send.
        assertThat(StandardWebhookSigner.verify(payload, delivery.signature(), secret)).isTrue();

        api.deleteInvoice(invoiceId);
        api.deleteSubscription(InvoiceWebhookApi.subscriptionIdOf(registration));
    }

    @Test
    void shouldRejectTheSignatureWhenTheBodyIsTamperedWith() {

        final Map<String, Object> registration = api.register(receiver.endpointUrl());
        final String secret = InvoiceWebhookApi.secretOf(registration);
        final String invoiceId = api.createInvoice();

        awaitReceived(registration, 1);

        final ReceivedDelivery delivery = receiver.deliveries().getFirst();
        final SignedPayload tampered
            = new SignedPayload(delivery.id(), delivery.timestamp(), delivery.body() + "tampered");
        assertThat(StandardWebhookSigner.verify(tampered, delivery.signature(), secret)).isFalse();

        api.deleteInvoice(invoiceId);
        api.deleteSubscription(InvoiceWebhookApi.subscriptionIdOf(registration));
    }

    @Test
    void shouldRetryWithTheSameEventIdentifierWhenTheEndpointFailsFirst() {

        receiver.failNext(1);
        final Map<String, Object> registration = api.register(receiver.endpointUrl());
        final String invoiceId = api.createInvoice();

        awaitReceived(registration, ATTEMPTS_AFTER_ONE_FAILURE);

        final String eventId = receiver.deliveries().getFirst().id();
        // A retry is the same event sent again, so a consumer that saw the failed attempt can deduplicate it.
        assertThat(receiver.deliveries()).extracting(ReceivedDelivery::status, ReceivedDelivery::id)
            .containsExactly(tuple(WebhookReceiver.UNAVAILABLE_STATUS, eventId),
                tuple(WebhookReceiver.ACCEPTED_STATUS, eventId));

        api.deleteInvoice(invoiceId);
        api.deleteSubscription(InvoiceWebhookApi.subscriptionIdOf(registration));
    }

    @Test
    void shouldRecordTheDeliveryAsQueryableWhenDelivered() {

        final Map<String, Object> registration = api.register(receiver.endpointUrl());
        final String subscriptionId = InvoiceWebhookApi.subscriptionIdOf(registration);
        final String invoiceId = api.createInvoice();

        awaitReceived(registration, 1);

        assertThat(api.listDeliveries(subscriptionId)).isNotEmpty();

        api.deleteInvoice(invoiceId);
        api.deleteSubscription(subscriptionId);
    }

    private void awaitReceived(final Map<String, Object> registration, final int attempts) {

        final String subscriptionId = InvoiceWebhookApi.subscriptionIdOf(registration);
        // On timeout the failure carries the stored deliveries, so it tells an attempt that never happened (no row:
        // the event was not recorded) from one that was attempted and refused (a row with its status and error).
        await().atMost(DELIVERY_TIMEOUT)
            .untilAsserted(() -> assertThat(receiver.deliveries()).as(
                () -> "attempts received by the endpoint; stored deliveries: " + api.describeDeliveries(subscriptionId))
                .hasSizeGreaterThanOrEqualTo(attempts));
    }
}
