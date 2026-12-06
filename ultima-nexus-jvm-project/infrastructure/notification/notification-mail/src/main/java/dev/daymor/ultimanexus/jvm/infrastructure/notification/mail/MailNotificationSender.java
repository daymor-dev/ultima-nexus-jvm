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

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;

import org.jspecify.annotations.Nullable;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;

import dev.daymor.ultimanexus.jvm.application.contract.notification.Notification;
import dev.daymor.ultimanexus.jvm.application.contract.notification.NotificationAttachment;
import dev.daymor.ultimanexus.jvm.application.contract.notification.NotificationChannel;
import dev.daymor.ultimanexus.jvm.application.contract.notification.NotificationException;
import dev.daymor.ultimanexus.jvm.application.contract.notification.NotificationPort;
import dev.daymor.ultimanexus.jvm.application.contract.notification.NotificationResult;

/**
 * Delivers a notification as electronic mail through Spring's
 * {@link JavaMailSender}.
 *
 * <p>
 * The backend behind {@link NotificationChannel#MAIL}, the richest of the
 * channels: it is the only one that carries a subject, a text and an HTML
 * body together, and real file attachments. The neutral
 * {@link Notification} maps onto a MIME message with no mail type
 * appearing in the caller's code — the recipients become the message's
 * {@code To} addresses, the subject its subject, the two bodies a
 * {@code multipart/alternative} pair, and each
 * {@link NotificationAttachment} a MIME attachment part.
 * </p>
 *
 * <p>
 * Both bodies are sent as alternatives when the notification carries an
 * HTML body, so a recipient whose client renders markup sees the rich
 * form while a plain-text client still sees readable content. A
 * notification with only a text body produces a plain message rather than
 * a needless multipart one.
 * </p>
 *
 * <p>
 * The {@code From} address is configured for the environment rather than
 * set per send, because a mail server accepts only the senders it is
 * authorised for; a notification therefore names recipients but never its
 * own origin.
 * </p>
 *
 * {@snippet :
 *
 * NotificationPort port = new MailNotificationSender(javaMailSender, "no-reply@example.com");
 *
 * Notification notification = Notification.builder(NotificationChannel.MAIL, "user@example.com")
 *     .subject("Your invoice")
 *     .textBody("The invoice is attached.")
 *     .htmlBody("&lt;p&gt;The invoice is attached.&lt;/p&gt;")
 *     .attachment(NotificationAttachment.of("invoice.pdf", "application/pdf", pdfBytes))
 *     .build();
 *
 * NotificationResult result = port.notify(notification);
 * }
 *
 * @author Malcolm Rozé
 * @see    NotificationPort
 * @see    NotificationChannel#MAIL
 * @since  0.9.0
 */
public final class MailNotificationSender implements NotificationPort {

    /** The transport the message is handed to. */
    private final JavaMailSender javaMailSender;

    /** The configured origin address every message is sent from. */
    private final String from;

    /**
     * Creates a backend sending through the given transport from the
     * given configured origin address.
     *
     * @param javaMailSender the transport the message is handed to,
     *                       never {@code null}.
     * @param from           the origin address every message is sent
     *                       from, never {@code null}.
     */
    public MailNotificationSender(final JavaMailSender javaMailSender, final String from) {

        this.javaMailSender = Objects.requireNonNull(javaMailSender, "javaMailSender");
        this.from = Objects.requireNonNull(from, "from");
    }

    @Override
    public NotificationResult notify(final Notification notification) {

        Objects.requireNonNull(notification, "notification");

        final MimeMessage message = javaMailSender.createMimeMessage();

        try {

            populate(message, notification);
            javaMailSender.send(message);
        } catch (final MessagingException | MailException exception) {

            throw new NotificationException(
                "Mail notification to " + notification.recipients() + " could not be delivered", exception);
        }
        return NotificationResult.delivered(NotificationChannel.MAIL, messageId(message));
    }

    /**
     * Maps the neutral notification onto the MIME message.
     *
     * @param  message            the message to populate.
     * @param  notification       the notification to map.
     * @throws MessagingException when a recipient, body, or attachment
     *                            is rejected by the MIME layer.
     */
    private void populate(final MimeMessage message, final Notification notification) throws MessagingException {

        final List<NotificationAttachment> attachments = notification.attachments();
        final @Nullable String htmlBody = notification.htmlBody();
        final MimeMessageHelper helper
            = new MimeMessageHelper(message, multipartMode(attachments, htmlBody), StandardCharsets.UTF_8.name());

        helper.setFrom(from);
        helper.setTo(notification.recipients().toArray(new String[0]));

        final @Nullable String subject = notification.subject();

        if (subject != null) {

            helper.setSubject(subject);
        }

        if (htmlBody == null) {

            helper.setText(notification.textBody());
        } else {

            helper.setText(notification.textBody(), htmlBody);
        }

        for (final NotificationAttachment attachment: attachments) {

            addAttachment(helper, attachment);
        }
        notification.metadata().forEach((key, value) -> setHeaderQuietly(message, key, value));
    }

    /**
     * Adds one neutral attachment to the message as a MIME part.
     *
     * <p>
     * Each attachment is wrapped in its own resource because a MIME part
     * carries exactly one file's bytes.
     * </p>
     *
     * @param  helper             the helper building the message.
     * @param  attachment         the attachment to add.
     * @throws MessagingException when the MIME layer rejects the
     *                            attachment.
     */
    private static void addAttachment(final MimeMessageHelper helper, final NotificationAttachment attachment)
        throws MessagingException {

        helper.addAttachment(attachment.filename(), new ByteArrayResource(attachment.content()),
            attachment.contentType());
    }

    /**
     * Chooses the MIME structure the notification's content requires.
     *
     * <p>
     * Attachments need a {@code multipart/mixed} envelope wrapping the
     * bodies, while two alternative bodies alone need only a
     * {@code multipart/alternative} one. A notification with a single
     * text body needs no multipart structure at all, so it produces a
     * plain message rather than a needlessly nested one.
     * </p>
     *
     * @param  attachments the attachments the notification carries.
     * @param  htmlBody    the rich body, or {@code null} when the
     *                     notification carries only text.
     * @return             the multipart mode to build the message with.
     */
    private static int multipartMode(final List<NotificationAttachment> attachments, final @Nullable String htmlBody) {

        if (!attachments.isEmpty()) {

            return MimeMessageHelper.MULTIPART_MODE_MIXED_RELATED;
        }

        if (htmlBody == null) {

            return MimeMessageHelper.MULTIPART_MODE_NO;
        }
        return MimeMessageHelper.MULTIPART_MODE_MIXED;
    }

    /**
     * Adds one metadata entry as a mail header, ignoring a value the
     * MIME layer rejects.
     *
     * <p>
     * Metadata is free-form on the neutral notification while mail
     * headers are not, so a value that is not a legal header must not
     * fail an otherwise deliverable message.
     * </p>
     *
     * @param message the message to add the header to.
     * @param key     the header name.
     * @param value   the header value.
     */
    private static void setHeaderQuietly(final MimeMessage message, final String key, final String value) {

        try {

            message.setHeader(key, value);
        } catch (final MessagingException ignored) {

            // A metadata entry that is not a legal mail header is dropped rather than failing the send.
        }
    }

    /**
     * Reads the identifier the MIME layer assigned to the sent message.
     *
     * @param  message the sent message.
     * @return         the message identifier, or {@code null} when the
     *                 MIME layer exposed none.
     */
    private static @Nullable String messageId(final MimeMessage message) {

        try {

            return message.getMessageID();
        } catch (final MessagingException exception) {

            return null;
        }
    }
}
