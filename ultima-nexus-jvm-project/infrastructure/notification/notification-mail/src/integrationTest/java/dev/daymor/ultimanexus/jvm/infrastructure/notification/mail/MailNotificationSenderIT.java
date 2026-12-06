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

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.internet.MimeMultipart;

import com.icegreen.greenmail.configuration.GreenMailConfiguration;
import com.icegreen.greenmail.junit5.GreenMailExtension;
import com.icegreen.greenmail.util.ServerSetupTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.springframework.mail.javamail.JavaMailSenderImpl;

import dev.daymor.ultimanexus.jvm.application.contract.notification.Notification;
import dev.daymor.ultimanexus.jvm.application.contract.notification.NotificationAttachment;
import dev.daymor.ultimanexus.jvm.application.contract.notification.NotificationChannel;
import dev.daymor.ultimanexus.jvm.application.contract.notification.NotificationException;
import dev.daymor.ultimanexus.jvm.application.contract.notification.NotificationResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

/**
 * Integration tests for {@link MailNotificationSender} against a real
 * SMTP server.
 *
 * <p>
 * Exercise the mail layer alone: a real {@link JavaMailSenderImpl}
 * delivers to an in-process SMTP server, and the assertions read the
 * message the server actually received. No Spring context is involved,
 * so what is verified is the backend's own MIME mapping over a real
 * transport rather than any wiring around it.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@DisplayName("MailNotificationSender against a real SMTP server")
class MailNotificationSenderIT {

    /** The in-process SMTP server the backend delivers to. */
    @RegisterExtension
    static final GreenMailExtension GREEN_MAIL
        = new GreenMailExtension(ServerSetupTest.SMTP).withConfiguration(GreenMailConfiguration.aConfig())
            .withPerMethodLifecycle(true);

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

    /** How long to wait for the server to receive a message. */
    private static final long RECEIVE_TIMEOUT_MILLIS = 5000L;

    /** The attachment content used across the tests. */
    private static final byte[] CONTENT = {
        1, 2, 3, 4
    };

    /** The backend under test, wired to the running server. */
    private MailNotificationSender sender;

    @BeforeEach
    void setUp() {

        final JavaMailSenderImpl javaMailSender = new JavaMailSenderImpl();
        javaMailSender.setHost(GREEN_MAIL.getSmtp().getBindTo());
        javaMailSender.setPort(GREEN_MAIL.getSmtp().getPort());
        sender = new MailNotificationSender(javaMailSender, FROM);
    }

    @Test
    @DisplayName("should deliver the subject, sender, recipient, and body to the server")
    void shouldDeliverTheSubjectSenderRecipientAndBodyToTheServer() throws MessagingException, IOException {

        final NotificationResult result
            = sender.notify(Notification.of(NotificationChannel.MAIL, RECIPIENT, SUBJECT, TEXT_BODY));

        assertThat(result.delivered()).isTrue();
        assertThat(result.channel()).isEqualTo(NotificationChannel.MAIL);
        assertThat(GREEN_MAIL.waitForIncomingEmail(RECEIVE_TIMEOUT_MILLIS, 1)).isTrue();

        final MimeMessage received = GREEN_MAIL.getReceivedMessages()[0];
        assertThat(received.getSubject()).isEqualTo(SUBJECT);
        assertThat(received.getFrom()[0]).hasToString(FROM);
        assertThat(received.getAllRecipients()[0]).hasToString(RECIPIENT);
        assertThat(received.getContent().toString()).contains(TEXT_BODY);
    }

    @Test
    @DisplayName("should deliver both bodies so a plain-text client still reads the notification")
    void shouldDeliverBothBodiesSoPlainTextClientStillReadsTheNotification() throws MessagingException, IOException {

        sender.notify(Notification.builder(NotificationChannel.MAIL, RECIPIENT)
            .subject(SUBJECT)
            .textBody(TEXT_BODY)
            .htmlBody(HTML_BODY)
            .build());

        assertThat(GREEN_MAIL.waitForIncomingEmail(RECEIVE_TIMEOUT_MILLIS, 1)).isTrue();

        final MimeMessage received = GREEN_MAIL.getReceivedMessages()[0];
        final MimeMultipart root = (MimeMultipart) received.getContent();
        final MimeMultipart alternative = (MimeMultipart) root.getBodyPart(0).getContent();

        assertThat(alternative.getContentType()).contains("multipart/alternative");
        assertThat(alternative.getBodyPart(0).getContent()).isEqualTo(TEXT_BODY);
        assertThat(alternative.getBodyPart(1).getContent()).isEqualTo(HTML_BODY);
    }

    @Test
    @DisplayName("should deliver the attachment with its filename, media type, and content intact")
    void shouldDeliverTheAttachmentWithFilenameMediaTypeAndContentIntact() throws MessagingException, IOException {

        sender.notify(Notification.builder(NotificationChannel.MAIL, RECIPIENT)
            .subject(SUBJECT)
            .textBody(TEXT_BODY)
            .attachment(NotificationAttachment.of(FILENAME, PDF, CONTENT))
            .build());

        assertThat(GREEN_MAIL.waitForIncomingEmail(RECEIVE_TIMEOUT_MILLIS, 1)).isTrue();

        final MimeMessage received = GREEN_MAIL.getReceivedMessages()[0];
        final MimeMultipart root = (MimeMultipart) received.getContent();

        assertThat(root.getContentType()).contains("multipart/mixed");
        assertThat(root.getBodyPart(1).getFileName()).isEqualTo(FILENAME);
        assertThat(root.getBodyPart(1).getContentType()).contains(PDF);
        assertThat(root.getBodyPart(1).getInputStream().readAllBytes()).isEqualTo(CONTENT);
    }

    @Test
    @DisplayName("should deliver one message per recipient the notification names")
    void shouldDeliverOneMessagePerRecipientTheNotificationNames() {

        final String second = "second@example.com";

        sender.notify(Notification.builder(NotificationChannel.MAIL, RECIPIENT)
            .recipient(second)
            .subject(SUBJECT)
            .textBody(TEXT_BODY)
            .build());

        assertThat(GREEN_MAIL.waitForIncomingEmail(RECEIVE_TIMEOUT_MILLIS, 2)).isTrue();
        assertThat(GREEN_MAIL.getReceivedMessages()).hasSize(2);
    }

    @Test
    @DisplayName("should raise a notification exception when the mail server is unreachable")
    void shouldRaiseTheNotificationExceptionWhenMailServerIsUnreachable() {

        final JavaMailSenderImpl unreachable = new JavaMailSenderImpl();
        unreachable.setHost(GREEN_MAIL.getSmtp().getBindTo());
        unreachable.setPort(GREEN_MAIL.getSmtp().getPort() + 1);

        final MailNotificationSender failing = new MailNotificationSender(unreachable, FROM);
        final Notification notification = Notification.of(NotificationChannel.MAIL, RECIPIENT, SUBJECT, TEXT_BODY);

        assertThatExceptionOfType(NotificationException.class).isThrownBy(() -> failing.notify(notification))
            .withMessageContaining(RECIPIENT);
    }
}
