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

package dev.daymor.ultimanexus.jvm.infrastructure.notification.inbound.webhook;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.notification.InboundNotification;
import dev.daymor.ultimanexus.jvm.application.contract.notification.NotificationChannel;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link InboundWebhookReceiver}, verifying that an
 * unauthentic delivery never reaches the application, that a redelivery is
 * handled once, and that the work runs off the request thread.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class InboundWebhookReceiverTest {

    /** The shared signing secret the fixtures use. */
    private static final String SECRET = "s3cr3t";

    /** The raw body every fixture delivery carries. */
    private static final byte[] BODY = "{\"event\":\"delivered\"}".getBytes(StandardCharsets.UTF_8);

    /** The message identifier the fixture delivery carries. */
    private static final String MESSAGE_ID = "msg-1";

    /** A second message identifier used by the distinct-message fixture. */
    private static final String OTHER_MESSAGE_ID = "msg-2";

    /** Runs the handler inline so the assertion sees its effect. */
    private static final Executor INLINE = Runnable::run;

    private static InboundNotification delivery(final String messageId) {

        return InboundNotification.builder(NotificationChannel.WEBHOOK, "provider@example.test", messageId)
            .textBody("delivered")
            .build();
    }

    private static String signatureFor(final byte[] body) {

        return new SigningProbe(SECRET).sign(body);
    }

    private static InboundWebhookReceiver receiver(final List<String> handled, final Executor executor) {

        return new InboundWebhookReceiver(inbound -> handled.add(inbound.messageId()),
            new WebhookSignatureVerifier(SECRET), new InMemoryInboundMessageLedger(), executor);
    }

    @Test
    void shouldRejectDeliveryCarryingNoSignature() {

        final List<String> handled = new ArrayList<>();

        final InboundWebhookReceiver.Outcome outcome
            = receiver(handled, INLINE).receive(BODY, null, delivery(MESSAGE_ID));

        assertThat(outcome).isEqualTo(InboundWebhookReceiver.Outcome.REJECTED);
        assertThat(handled).as("an unsigned delivery never reaches the application").isEmpty();
    }

    @Test
    void shouldRejectDeliveryWhoseSignatureMismatches() {

        final List<String> handled = new ArrayList<>();

        final InboundWebhookReceiver.Outcome outcome = receiver(handled, INLINE).receive(BODY,
            signatureFor("{\"event\":\"tampered\"}".getBytes(StandardCharsets.UTF_8)), delivery(MESSAGE_ID));

        assertThat(outcome).isEqualTo(InboundWebhookReceiver.Outcome.REJECTED);
        assertThat(handled).isEmpty();
    }

    @Test
    void shouldAcceptAnAuthenticDelivery() {

        final List<String> handled = new ArrayList<>();

        final InboundWebhookReceiver.Outcome outcome
            = receiver(handled, INLINE).receive(BODY, signatureFor(BODY), delivery(MESSAGE_ID));

        assertThat(outcome).isEqualTo(InboundWebhookReceiver.Outcome.ACCEPTED);
        assertThat(handled).containsExactly(MESSAGE_ID);
    }

    @Test
    void shouldHandleRedeliveredMessageOnlyOnce() {

        final List<String> handled = new ArrayList<>();
        final InboundWebhookReceiver receiver = receiver(handled, INLINE);
        final String signature = signatureFor(BODY);

        receiver.receive(BODY, signature, delivery(MESSAGE_ID));
        final InboundWebhookReceiver.Outcome repeat = receiver.receive(BODY, signature, delivery(MESSAGE_ID));

        assertThat(repeat).isEqualTo(InboundWebhookReceiver.Outcome.DUPLICATE);
        assertThat(handled).as("a provider's retry must not run the work twice").containsExactly(MESSAGE_ID);
    }

    @Test
    void shouldHandleDistinctMessagesSeparately() {

        final List<String> handled = new ArrayList<>();
        final InboundWebhookReceiver receiver = receiver(handled, INLINE);
        final String signature = signatureFor(BODY);

        receiver.receive(BODY, signature, delivery(MESSAGE_ID));
        receiver.receive(BODY, signature, delivery(OTHER_MESSAGE_ID));

        assertThat(handled).containsExactly(MESSAGE_ID, OTHER_MESSAGE_ID);
    }

    @Test
    void shouldRunTheHandlingOffTheRequestThread() {

        final List<String> handled = new ArrayList<>();
        final List<Runnable> deferred = new ArrayList<>();

        final InboundWebhookReceiver.Outcome outcome
            = receiver(handled, deferred::add).receive(BODY, signatureFor(BODY), delivery(MESSAGE_ID));

        assertThat(outcome).as("the provider is acknowledged before the work runs")
            .isEqualTo(InboundWebhookReceiver.Outcome.ACCEPTED);
        assertThat(handled).as("nothing has run on the request thread").isEmpty();
        assertThat(deferred).hasSize(1);
    }

    @Test
    void shouldAcceptEveryDeliveryWhenNoSecretIsConfigured() {

        final List<String> handled = new ArrayList<>();
        final InboundWebhookReceiver receiver = new InboundWebhookReceiver(inbound -> handled.add(inbound.messageId()),
            new WebhookSignatureVerifier(""), new InMemoryInboundMessageLedger(), INLINE);

        final InboundWebhookReceiver.Outcome outcome = receiver.receive(BODY, null, delivery(MESSAGE_ID));

        assertThat(outcome).isEqualTo(InboundWebhookReceiver.Outcome.ACCEPTED);
        assertThat(handled).containsExactly(MESSAGE_ID);
    }
}
