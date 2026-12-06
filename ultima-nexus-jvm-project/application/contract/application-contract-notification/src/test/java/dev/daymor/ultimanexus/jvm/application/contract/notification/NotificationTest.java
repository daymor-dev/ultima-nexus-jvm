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

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

/**
 * Unit tests for the neutral outbound {@link Notification} carrier.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@DisplayName("Notification")
class NotificationTest {

    /** A recipient used across the tests. */
    private static final String RECIPIENT = "user@example.com";

    /** A body used across the tests. */
    private static final String BODY = "Thanks for signing up.";

    /** A second recipient used across the tests. */
    private static final String SECOND_RECIPIENT = "second@example.com";

    /** The attachment filename used across the tests. */
    private static final String FILENAME = "invoice.pdf";

    /** The attachment media type used across the tests. */
    private static final String PDF = "application/pdf";

    /** A subject used across the tests. */
    private static final String SUBJECT = "Welcome";

    /** A metadata key used across the tests. */
    private static final String CAMPAIGN = "campaign";

    /** A metadata value used across the tests. */
    private static final String ONBOARDING = "onboarding";

    /** An operations recipient used across the tests. */
    private static final String OPS = "ops@example.com";

    /** The attachment payload used across the tests. */
    private static final String INVOICE = "invoice";

    /** The rich body used across the tests. */
    private static final String HTML_BODY = "<p>" + BODY + "</p>";

    /** A metadata key that sorts after the others alphabetically. */
    private static final String ZETA = "zeta";

    /** A metadata key that sorts before the others alphabetically. */
    private static final String ALPHA = "alpha";

    @Test
    @DisplayName("should carry every field when built through the builder")
    void shouldCarryEveryFieldWhenBuiltThroughTheBuilder() {

        final NotificationAttachment attachment = NotificationAttachment.of(FILENAME, PDF, new byte[] {
            1, 2, 3
        });

        final Notification notification = Notification.builder(NotificationChannel.MAIL, RECIPIENT)
            .recipient(SECOND_RECIPIENT)
            .subject(SUBJECT)
            .textBody(BODY)
            .htmlBody(HTML_BODY)
            .attachment(attachment)
            .metadata(CAMPAIGN, ONBOARDING)
            .build();

        assertThat(notification.channel()).isEqualTo(NotificationChannel.MAIL);
        assertThat(notification.recipients()).containsExactly(RECIPIENT, SECOND_RECIPIENT);
        assertThat(notification.subject()).isEqualTo(SUBJECT);
        assertThat(notification.textBody()).isEqualTo(BODY);
        assertThat(notification.htmlBody()).isEqualTo(HTML_BODY);
        assertThat(notification.attachments()).containsExactly(attachment);
        assertThat(notification.metadata()).containsExactly(Map.entry(CAMPAIGN, ONBOARDING));
    }

    @Test
    @DisplayName("should default the optional fields when only a recipient is given")
    void shouldDefaultTheOptionalFieldsWhenOnlyOneRecipientIsGiven() {

        final Notification notification = Notification.builder(NotificationChannel.SMS, "+15550100").build();

        assertThat(notification.subject()).isNull();
        assertThat(notification.htmlBody()).isNull();
        assertThat(notification.textBody()).isEmpty();
        assertThat(notification.attachments()).isEmpty();
        assertThat(notification.metadata()).isEmpty();
    }

    @Test
    @DisplayName("should reject a notification with no recipient")
    void shouldRejectTheNotificationWithNoRecipient() {

        assertThatExceptionOfType(IllegalArgumentException.class)
            .isThrownBy(
                () -> new Notification(NotificationChannel.MAIL, List.of(), null, BODY, null, List.of(), Map.of()))
            .withMessageContaining("recipient");
    }

    @Test
    @DisplayName("should reject a null channel")
    void shouldRejectTheNullChannel() {

        assertThatNullPointerException()
            .isThrownBy(() -> new Notification(null, List.of(RECIPIENT), null, BODY, null, List.of(), Map.of()));
    }

    @Test
    @DisplayName("should preserve metadata iteration order")
    void shouldPreserveMetadataIterationOrder() {

        final Map<String, String> source = new LinkedHashMap<>();
        source.put(ZETA, "1");
        source.put(ALPHA, "2");
        source.put("mu", "3");

        final Notification notification
            = new Notification(NotificationChannel.MAIL, List.of(RECIPIENT), null, BODY, null, List.of(), source);

        assertThat(notification.metadata().keySet()).containsExactly(ZETA, ALPHA, "mu");
    }

    @Test
    @DisplayName("should not expose later mutations of the source collections")
    void shouldNotExposeLaterMutationsOfTheSourceCollections() {

        final Notification notification = Notification.builder(NotificationChannel.MAIL, RECIPIENT).build();

        assertThatExceptionOfType(UnsupportedOperationException.class)
            .isThrownBy(() -> notification.recipients().add("intruder@example.com"));
    }

    @Test
    @DisplayName("should keep the content when re-addressed to another channel")
    void shouldKeepTheContentWhenReAddressedToAnotherChannel() {

        final Notification mail
            = Notification.builder(NotificationChannel.MAIL, RECIPIENT).subject(SUBJECT).textBody(BODY).build();

        final Notification sms = mail.withChannel(NotificationChannel.SMS);

        assertThat(sms.channel()).isEqualTo(NotificationChannel.SMS);
        assertThat(sms.subject()).isEqualTo(SUBJECT);
        assertThat(sms.textBody()).isEqualTo(BODY);
        assertThat(sms.recipients()).isEqualTo(mail.recipients());
    }

    @Test
    @DisplayName("should keep the content when re-addressed to other recipients")
    void shouldKeepTheContentWhenReAddressedToOtherRecipients() {

        final Notification original = Notification.builder(NotificationChannel.MAIL, RECIPIENT).textBody(BODY).build();

        final Notification redirected = original.withRecipients(List.of(OPS));

        assertThat(redirected.recipients()).containsExactly(OPS);
        assertThat(redirected.textBody()).isEqualTo(BODY);
    }

    @Test
    @DisplayName("should copy the attachment content so it cannot be mutated after construction")
    void shouldCopyTheAttachmentContentSoItCannotBeMutatedAfterConstruction() {

        final byte[] content = INVOICE.getBytes(StandardCharsets.UTF_8);
        final NotificationAttachment attachment = NotificationAttachment.of(FILENAME, PDF, content);

        content[0] = 0;
        attachment.content()[1] = 0;

        assertThat(attachment.content()).isEqualTo(INVOICE.getBytes(StandardCharsets.UTF_8));
        assertThat(attachment.size()).isEqualTo(INVOICE.length());
    }
}
