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

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

/**
 * A vendor-neutral outbound notification.
 *
 * <p>
 * The immutable carrier the generated output adapter hands to
 * {@link NotificationPort#notify}. It names the {@link NotificationChannel} to
 * deliver over, the {@code recipients} in that channel's own addressing
 * (a mail address, a phone number, a device token, a chat room, a
 * webhook URL — the backend interprets them), an optional
 * {@code subject}, a plain {@code textBody}, an optional rich
 * {@code htmlBody}, {@code attachments}, and free-form {@code metadata}.
 * </p>
 *
 * <p>
 * Not every channel honours every field, and that is deliberate: one
 * neutral shape fans out to several channels from a single write, each
 * backend consuming what its channel supports and ignoring the rest.
 * Because a fan-out sends the same content over several channels, the
 * body is carried in both a plain and a rich form rather than a single
 * pre-formatted string.
 * </p>
 *
 * <p>
 * No mail, SMS, push, chat, or HTTP type appears here, so the same
 * notification is deliverable by any backend and the generated adapter
 * never changes when the backend does.
 * </p>
 *
 * {@snippet :
 *
 * Notification notification = Notification.builder(NotificationChannel.MAIL, "user@example.com")
 *     .subject("Welcome")
 *     .textBody("Thanks for signing up.")
 *     .htmlBody("&lt;p&gt;Thanks for signing up.&lt;/p&gt;")
 *     .metadata("campaign", "onboarding")
 *     .build();
 *
 * NotificationResult result = notificationPort.notify(notification);
 * }
 *
 * @param  channel     the channel to deliver over.
 * @param  recipients  the recipients in the channel's own addressing;
 *                     never empty, iteration-order preserved.
 * @param  subject     the subject or title, or {@code null} for a
 *                     channel with no subject concept.
 * @param  textBody    the plain-text body, never {@code null}, possibly
 *                     empty.
 * @param  htmlBody    the rich body, or {@code null} when the
 *                     notification carries only text.
 * @param  attachments the attachments, never {@code null}, possibly
 *                     empty, iteration-order preserved.
 * @param  metadata    free-form per-send values a backend may map onto
 *                     provider headers or a push data payload; never
 *                     {@code null}, iteration-order preserved.
 * @author             Malcolm Rozé
 * @see                NotificationPort
 * @see                NotificationResult
 * @since              0.9.0
 */
public record Notification(
    NotificationChannel channel, List<String> recipients, @Nullable String subject, String textBody,
    @Nullable String htmlBody, List<NotificationAttachment> attachments, Map<String, String> metadata) {

    /** The name of the channel component, used in null checks. */
    private static final String CHANNEL = "channel";

    /** The name of the recipients component, used in null checks. */
    private static final String RECIPIENTS = "recipients";

    /** The name of the text-body component, used in null checks. */
    private static final String TEXT_BODY = "textBody";

    /**
     * Canonical constructor enforcing non-null components, a non-empty
     * recipient list, and defensive order-preserving copies of the
     * collections.
     *
     * @param  channel                  the channel to deliver over.
     * @param  recipients               the recipients.
     * @param  subject                  the subject, or {@code null}.
     * @param  textBody                 the plain-text body.
     * @param  htmlBody                 the rich body, or {@code null}.
     * @param  attachments              the attachments.
     * @param  metadata                 the free-form metadata.
     * @throws IllegalArgumentException when no recipient is given, since
     *                                  a notification with nowhere to go
     *                                  cannot be delivered by any
     *                                  backend.
     */
    public Notification {

        Objects.requireNonNull(channel, CHANNEL);
        Objects.requireNonNull(recipients, RECIPIENTS);
        Objects.requireNonNull(textBody, TEXT_BODY);
        Objects.requireNonNull(attachments, "attachments");
        Objects.requireNonNull(metadata, "metadata");

        if (recipients.isEmpty()) {

            throw new IllegalArgumentException("A notification requires at least one recipient");
        }
        recipients = Collections.unmodifiableList(new ArrayList<>(recipients));
        attachments = Collections.unmodifiableList(new ArrayList<>(attachments));
        metadata = Collections.unmodifiableMap(new LinkedHashMap<>(metadata));
    }

    /**
     * Creates a notification carrying a subject and a plain-text body to
     * a single recipient — the common case for every channel.
     *
     * @param  channel   the channel to deliver over.
     * @param  recipient the recipient in the channel's own addressing.
     * @param  subject   the subject or title, or {@code null}.
     * @param  textBody  the plain-text body.
     * @return           the notification.
     */
    public static Notification of(
        final NotificationChannel channel, final String recipient, final @Nullable String subject,
        final String textBody) {

        return builder(channel, recipient).subject(subject).textBody(textBody).build();
    }

    /**
     * Creates a builder for a notification on the given channel to the
     * given first recipient.
     *
     * @param  channel   the channel to deliver over.
     * @param  recipient the first recipient in the channel's own
     *                   addressing.
     * @return           the builder.
     */
    public static Builder builder(final NotificationChannel channel, final String recipient) {

        return new Builder(channel).recipient(recipient);
    }

    /**
     * Returns a copy of this notification addressed to the given
     * channel, so one neutral content fans out across the channels a
     * single write names without rebuilding it per channel.
     *
     * @param  target the channel the copy is delivered over.
     * @return        the notification on the target channel.
     */
    public Notification withChannel(final NotificationChannel target) {

        return new Notification(target, recipients, subject, textBody, htmlBody, attachments, metadata);
    }

    /**
     * Returns a copy of this notification addressed to the given
     * recipients, used when a backend resolves the configured default
     * recipients for a channel the send named none for.
     *
     * @param  target the recipients the copy is delivered to.
     * @return        the notification addressed to the target
     *                recipients.
     */
    public Notification withRecipients(final List<String> target) {

        return new Notification(channel, target, subject, textBody, htmlBody, attachments, metadata);
    }

    /**
     * Builds a {@link Notification}, defaulting every field a channel
     * may leave unset.
     *
     * <p>
     * A notification spans channels of very different shapes, so most of
     * its fields are optional and only the channel and a recipient are
     * required. The builder keeps that clear at the call site and
     * preserves the order recipients and attachments are added in.
     * </p>
     *
     * {@snippet :
     *
     * Notification notification = Notification.builder(NotificationChannel.MAIL, "first@example.com")
     *     .recipient("second@example.com")
     *     .subject("Your invoice")
     *     .textBody("The invoice is attached.")
     *     .attachment(NotificationAttachment.of("invoice.pdf", "application/pdf", pdfBytes))
     *     .build();
     * }
     *
     * @author Malcolm Rozé
     * @see    Notification
     * @since  0.9.0
     */
    public static final class Builder {

        /** The channel the notification is delivered over. */
        private final NotificationChannel channel;

        /** The recipients, in the order they were added. */
        private final List<String> pendingRecipients = new ArrayList<>();

        /** The attachments, in the order they were added. */
        private final List<NotificationAttachment> pendingAttachments = new ArrayList<>();

        /** The free-form metadata, in insertion order. */
        private final Map<String, String> pendingMetadata = new LinkedHashMap<>();

        /** The subject or title, or {@code null} when unset. */
        private @Nullable String pendingSubject;

        /** The plain-text body. */
        private String pendingTextBody = "";

        /** The rich body, or {@code null} when unset. */
        private @Nullable String pendingHtmlBody;

        private Builder(final NotificationChannel channel) {

            this.channel = Objects.requireNonNull(channel, CHANNEL);
        }

        /**
         * Adds a recipient in the channel's own addressing.
         *
         * @param  recipient the recipient to add.
         * @return           this builder.
         */
        public Builder recipient(final String recipient) {

            pendingRecipients.add(Objects.requireNonNull(recipient, "recipient"));
            return this;
        }

        /**
         * Adds every given recipient in iteration order.
         *
         * @param  additional the recipients to add.
         * @return            this builder.
         */
        public Builder recipients(final List<String> additional) {

            Objects.requireNonNull(additional, RECIPIENTS).forEach(this::recipient);
            return this;
        }

        /**
         * Sets the subject or title, ignored by channels with no subject
         * concept.
         *
         * @param  value the subject, or {@code null} for none.
         * @return       this builder.
         */
        public Builder subject(final @Nullable String value) {

            pendingSubject = value;
            return this;
        }

        /**
         * Sets the plain-text body every channel can deliver.
         *
         * @param  value the plain-text body.
         * @return       this builder.
         */
        public Builder textBody(final String value) {

            pendingTextBody = Objects.requireNonNull(value, TEXT_BODY);
            return this;
        }

        /**
         * Sets the rich body, used by channels that render markup and
         * ignored by the rest.
         *
         * @param  value the rich body, or {@code null} for none.
         * @return       this builder.
         */
        public Builder htmlBody(final @Nullable String value) {

            pendingHtmlBody = value;
            return this;
        }

        /**
         * Adds an attachment, honoured only by channels with an
         * attachment concept.
         *
         * @param  attachment the attachment to add.
         * @return            this builder.
         */
        public Builder attachment(final NotificationAttachment attachment) {

            pendingAttachments.add(Objects.requireNonNull(attachment, "attachment"));
            return this;
        }

        /**
         * Adds a free-form metadata entry a backend may map onto a
         * provider header or a push data payload.
         *
         * @param  key   the metadata key.
         * @param  value the metadata value.
         * @return       this builder.
         */
        public Builder metadata(final String key, final String value) {

            pendingMetadata.put(Objects.requireNonNull(key, "key"), Objects.requireNonNull(value, "value"));
            return this;
        }

        /**
         * Builds the immutable notification.
         *
         * @return the notification.
         */
        public Notification build() {

            return new Notification(channel, pendingRecipients, pendingSubject, pendingTextBody, pendingHtmlBody,
                pendingAttachments, pendingMetadata);
        }
    }
}
