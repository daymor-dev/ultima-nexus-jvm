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

package dev.daymor.ultimanexus.jvm.application.contract.notification;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

/**
 * Unit tests for the neutral {@link InboundNotification} carrier and its
 * {@link InboundSource} envelope.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@DisplayName("InboundNotification")
class InboundNotificationTest {

    /** The sender used across the tests. */
    private static final String FROM = "sender@example.com";

    /** The provider message identifier used across the tests. */
    private static final String MESSAGE_ID = "provider-message-id";

    /** The addressee used across the tests. */
    private static final String TO = "support@example.com";

    /** The subject used across the tests. */
    private static final String SUBJECT = "Re: Your invoice";

    /** The body used across the tests. */
    private static final String BODY = "Thanks, received.";

    @Test
    @DisplayName("should read the envelope fields straight off the record")
    void shouldReadTheEnvelopeFieldsStraightOffTheRecord() {

        final InboundNotification inbound = InboundNotification.builder(NotificationChannel.MAIL, FROM, MESSAGE_ID)
            .recipient(TO)
            .subject(SUBJECT)
            .textBody(BODY)
            .build();

        assertThat(inbound.channel()).isEqualTo(NotificationChannel.MAIL);
        assertThat(inbound.from()).isEqualTo(FROM);
        assertThat(inbound.messageId()).isEqualTo(MESSAGE_ID);
        assertThat(inbound.source()).isEqualTo(InboundSource.of(NotificationChannel.MAIL, FROM, MESSAGE_ID));
        assertThat(inbound.recipients()).containsExactly(TO);
        assertThat(inbound.subject()).isEqualTo(SUBJECT);
        assertThat(inbound.textBody()).isEqualTo(BODY);
    }

    @Test
    @DisplayName("should reject a blank message identifier so receiving stays idempotent")
    void shouldRejectTheBlankMessageIdentifierSoReceivingStaysIdempotent() {

        assertThatExceptionOfType(IllegalArgumentException.class)
            .isThrownBy(() -> InboundSource.of(NotificationChannel.MAIL, FROM, "   "))
            .withMessageContaining("message identifier");
    }

    @Test
    @DisplayName("should reject a blank message identifier when built through the builder")
    void shouldRejectTheBlankMessageIdentifierWhenBuiltThroughTheBuilder() {

        final InboundNotification.Builder builder = InboundNotification.builder(NotificationChannel.MAIL, FROM, "");

        assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(builder::build);
    }

    @Test
    @DisplayName("should treat two messages with the same envelope as the same message")
    void shouldTreatTwoMessagesWithTheSameEnvelopeAsTheSameMessage() {

        final InboundSource first = InboundSource.of(NotificationChannel.MAIL, FROM, MESSAGE_ID);
        final InboundSource redelivered = InboundSource.of(NotificationChannel.MAIL, FROM, MESSAGE_ID);

        assertThat(redelivered).isEqualTo(first).hasSameHashCodeAs(first);
    }

    @Test
    @DisplayName("should default the optional fields when the provider payload omits them")
    void shouldDefaultTheOptionalFieldsWhenTheProviderPayloadOmitsThem() {

        final InboundNotification inbound
            = InboundNotification.builder(NotificationChannel.SMS, "+15550100", MESSAGE_ID).build();

        assertThat(inbound.subject()).isNull();
        assertThat(inbound.htmlBody()).isNull();
        assertThat(inbound.textBody()).isEmpty();
        assertThat(inbound.recipients()).isEmpty();
        assertThat(inbound.attachments()).isEmpty();
        assertThat(inbound.metadata()).isEmpty();
    }

    @Test
    @DisplayName("should expose unmodifiable collections")
    void shouldExposeUnmodifiableCollections() {

        final InboundNotification inbound
            = new InboundNotification(InboundSource.of(NotificationChannel.MAIL, FROM, MESSAGE_ID), List.of(TO), null,
                "", null, List.of(), Map.of());

        assertThatExceptionOfType(UnsupportedOperationException.class)
            .isThrownBy(() -> inbound.recipients().add("intruder@example.com"));
    }
}
