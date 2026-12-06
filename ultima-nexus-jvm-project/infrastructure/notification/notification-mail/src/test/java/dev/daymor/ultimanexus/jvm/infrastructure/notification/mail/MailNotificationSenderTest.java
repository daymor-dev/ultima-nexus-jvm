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

package dev.daymor.ultimanexus.jvm.infrastructure.notification.mail;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Properties;

import jakarta.mail.MessagingException;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.internet.MimeMultipart;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;

import dev.daymor.ultimanexus.jvm.application.contract.notification.Notification;
import dev.daymor.ultimanexus.jvm.application.contract.notification.NotificationAttachment;
import dev.daymor.ultimanexus.jvm.application.contract.notification.NotificationChannel;
import dev.daymor.ultimanexus.jvm.application.contract.notification.NotificationException;
import dev.daymor.ultimanexus.jvm.application.contract.notification.NotificationResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.BDDMockito.willThrow;

/**
 * Unit tests for {@link MailNotificationSender}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("MailNotificationSender")
class MailNotificationSenderTest {

    /** The configured origin address used across the tests. */
    private static final String FROM = "no-reply@example.com";

    /** The recipient used across the tests. */
    private static final String RECIPIENT = "user@example.com";

    /** The subject used across the tests. */
    private static final String SUBJECT = "Your invoice";

    /** The plain-text body used across the tests. */
    private static final String TEXT_BODY = "The invoice is attached.";

    /** The rich body used across the tests. */
    private static final String HTML_BODY = "<p>The invoice is attached.</p>";

    /** The attachment filename used across the tests. */
    private static final String FILENAME = "invoice.pdf";

    /** The attachment media type used across the tests. */
    private static final String PDF = "application/pdf";

    /** The metadata key mapped onto a mail header. */
    private static final String HEADER_NAME = "X-Campaign";

    /** The metadata value mapped onto a mail header. */
    private static final String HEADER_VALUE = "onboarding";

    /** The attachment content used across the tests. */
    private static final byte[] CONTENT = {
        1, 2, 3, 4
    };

    /** The transport the sender hands the message to. */
    @Mock
    private JavaMailSender javaMailSender;

    /** Captures the message the sender handed to the transport. */
    @Captor
    private ArgumentCaptor<MimeMessage> messageCaptor;

    /** The sender under test. */
    private MailNotificationSender sender;

    @BeforeEach
    void setUp() {

        sender = new MailNotificationSender(javaMailSender, FROM);
    }

    @Test
    @DisplayName("should map the subject, recipient, and text body onto the message")
    void shouldMapTheSubjectRecipientAndTextBodyOntoTheMessage() throws MessagingException, IOException {

        given(javaMailSender.createMimeMessage()).willReturn(emptyMessage());

        final NotificationResult result
            = sender.notify(Notification.of(NotificationChannel.MAIL, RECIPIENT, SUBJECT, TEXT_BODY));

        assertThat(result.delivered()).isTrue();
        assertThat(result.channel()).isEqualTo(NotificationChannel.MAIL);

        final MimeMessage sent = captureSentMessage();
        assertThat(sent.getSubject()).isEqualTo(SUBJECT);
        assertThat(sent.getFrom()[0]).hasToString(FROM);
        assertThat(sent.getAllRecipients()[0]).hasToString(RECIPIENT);
        assertThat(sent.getContent()).isEqualTo(TEXT_BODY);
    }

    @Test
    @DisplayName("should carry the text and rich bodies as alternatives when both are given")
    void shouldCarryTheTextAndRichBodiesAsAlternativesWhenBothAreGiven() throws MessagingException, IOException {

        given(javaMailSender.createMimeMessage()).willReturn(emptyMessage());

        sender.notify(Notification.builder(NotificationChannel.MAIL, RECIPIENT)
            .subject(SUBJECT)
            .textBody(TEXT_BODY)
            .htmlBody(HTML_BODY)
            .build());

        final MimeMultipart root = (MimeMultipart) captureSentMessage().getContent();
        final MimeMultipart alternative = (MimeMultipart) root.getBodyPart(0).getContent();

        assertThat(alternative.getContentType()).contains("multipart/alternative");
        assertThat(alternative.getCount()).isEqualTo(2);
        assertThat(alternative.getBodyPart(0).getContent()).isEqualTo(TEXT_BODY);
        assertThat(alternative.getBodyPart(1).getContent()).isEqualTo(HTML_BODY);
    }

    @Test
    @DisplayName("should attach the notification attachment as a MIME part")
    void shouldAttachTheNotificationAttachmentAsMimePart() throws MessagingException, IOException {

        given(javaMailSender.createMimeMessage()).willReturn(emptyMessage());

        sender.notify(Notification.builder(NotificationChannel.MAIL, RECIPIENT)
            .subject(SUBJECT)
            .textBody(TEXT_BODY)
            .attachment(NotificationAttachment.of(FILENAME, PDF, CONTENT))
            .build());

        final MimeMessage sent = captureSentMessage();
        assertThat(sent.getContentType()).contains("multipart/mixed");

        final MimeMultipart mixed = (MimeMultipart) sent.getContent();
        assertThat(mixed.getBodyPart(1).getFileName()).isEqualTo(FILENAME);
        assertThat(mixed.getBodyPart(1).getContentType()).contains(PDF);
    }

    @Test
    @DisplayName("should address every recipient the notification names")
    void shouldAddressEveryRecipientTheNotificationNames() throws MessagingException, IOException {

        given(javaMailSender.createMimeMessage()).willReturn(emptyMessage());

        final String second = "second@example.com";

        sender.notify(new Notification(NotificationChannel.MAIL, List.of(RECIPIENT, second), SUBJECT, TEXT_BODY, null,
            List.of(), Map.of()));

        assertThat(captureSentMessage().getAllRecipients()).hasSize(2);
    }

    @Test
    @DisplayName("should carry a metadata entry as a mail header")
    void shouldCarryTheMetadataEntryAsMailHeader() throws MessagingException, IOException {

        given(javaMailSender.createMimeMessage()).willReturn(emptyMessage());

        sender.notify(new Notification(NotificationChannel.MAIL, List.of(RECIPIENT), SUBJECT, TEXT_BODY, null,
            List.of(), Map.of(HEADER_NAME, HEADER_VALUE)));

        assertThat(captureSentMessage().getHeader(HEADER_NAME)[0]).isEqualTo(HEADER_VALUE);
    }

    @Test
    @DisplayName("should translate a transport failure into a notification exception")
    void shouldTranslateTheTransportFailureIntoNotificationException() {

        given(javaMailSender.createMimeMessage()).willReturn(emptyMessage());
        willThrow(new MailSendException("mail server unreachable")).given(javaMailSender).send(any(MimeMessage.class));

        final Notification notification = Notification.of(NotificationChannel.MAIL, RECIPIENT, SUBJECT, TEXT_BODY);

        assertThatExceptionOfType(NotificationException.class).isThrownBy(() -> sender.notify(notification))
            .withMessageContaining(RECIPIENT)
            .withCauseInstanceOf(MailSendException.class);
    }

    /**
     * Returns the message handed to the transport, with its content
     * committed.
     *
     * <p>
     * A MIME message only materialises its content type and parts on
     * {@code saveChanges}, which the real transport performs as part of
     * sending. The mocked transport does not, so the test performs it to
     * observe the structure the sender actually built.
     * </p>
     *
     * @return                    the sent message, ready to inspect.
     * @throws MessagingException when the message cannot be committed.
     */
    private MimeMessage captureSentMessage() throws MessagingException {

        then(javaMailSender).should().send(messageCaptor.capture());

        final MimeMessage sent = messageCaptor.getValue();
        sent.saveChanges();
        return sent;
    }

    private static MimeMessage emptyMessage() {

        return new MimeMessage(Session.getInstance(new Properties()));
    }
}
