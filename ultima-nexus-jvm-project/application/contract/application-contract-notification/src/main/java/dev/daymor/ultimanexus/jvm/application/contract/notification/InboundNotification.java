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
 * A vendor-neutral inbound notification — a message received from a
 * channel rather than sent to one.
 *
 * <p>
 * The immutable carrier the generated inbound adapter hands to
 * {@link InboundNotificationPort#onInbound}. It is the mirror of
 * {@link Notification}: an {@link InboundSource} envelope naming the
 * channel it arrived on, the sender, and the provider's message
 * identifier, followed by the {@code recipients} it was addressed to,
 * the {@code subject}, both body forms, and {@code attachments}.
 * </p>
 *
 * <p>
 * The envelope is a type of its own because deduplication looks only at
 * the identity of a message, never at its content; {@link #channel()},
 * {@link #from()}, and {@link #messageId()} still read straight off this
 * record, so the split costs the caller nothing.
 * </p>
 *
 * <p>
 * Each provider posts its own payload shape; the inbound backend parses
 * that into this neutral record, so the use case behind the port is
 * written once and works for every provider and every channel.
 * </p>
 *
 * {@snippet :
 * InboundNotification inbound
 *     = InboundNotification.builder(NotificationChannel.MAIL, "sender@example.com", "provider-message-id")
 *         .recipient("support@example.com")
 *         .subject("Re: Your invoice")
 *         .textBody("Thanks, received.")
 *         .build();
 *
 * inboundNotificationPort.onInbound(inbound);
 * }
 *
 * @param  source      the provider envelope naming the channel, the
 *                     sender, and the message identifier.
 * @param  recipients  the addressees in the channel's own addressing;
 *                     never {@code null}, possibly empty,
 *                     iteration-order preserved.
 * @param  subject     the subject or title, or {@code null} when the
 *                     channel or message carried none.
 * @param  textBody    the plain-text body, never {@code null}, possibly
 *                     empty.
 * @param  htmlBody    the rich body, or {@code null} when the message
 *                     carried only text.
 * @param  attachments the received attachments; never {@code null},
 *                     possibly empty, iteration-order preserved.
 * @param  metadata    free-form provider values such as delivery
 *                     headers; never {@code null}, iteration-order
 *                     preserved.
 * @author             Malcolm Rozé
 * @see                InboundNotificationPort
 * @see                Notification
 * @since              0.9.0
 */
public record InboundNotification(
    InboundSource source, List<String> recipients, @Nullable String subject, String textBody, @Nullable String htmlBody,
    List<NotificationAttachment> attachments, Map<String, String> metadata) {

    /** The name of the text-body component, used in null checks. */
    private static final String TEXT_BODY = "textBody";

    /**
     * Canonical constructor enforcing non-null components and defensive
     * order-preserving copies of the collections.
     *
     * @param source      the provider envelope the message arrived
     *                    under.
     * @param recipients  the addressees.
     * @param subject     the subject, or {@code null}.
     * @param textBody    the plain-text body.
     * @param htmlBody    the rich body, or {@code null}.
     * @param attachments the received attachments.
     * @param metadata    the provider metadata.
     */
    public InboundNotification {

        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(recipients, "recipients");
        Objects.requireNonNull(textBody, TEXT_BODY);
        Objects.requireNonNull(attachments, "attachments");
        Objects.requireNonNull(metadata, "metadata");

        recipients = Collections.unmodifiableList(new ArrayList<>(recipients));
        attachments = Collections.unmodifiableList(new ArrayList<>(attachments));
        metadata = Collections.unmodifiableMap(new LinkedHashMap<>(metadata));
    }

    /**
     * Returns the channel the message arrived on.
     *
     * @return the channel, never {@code null}.
     */
    public NotificationChannel channel() {

        return source.channel();
    }

    /**
     * Returns the sender in the channel's own addressing.
     *
     * @return the sender, never {@code null}.
     */
    public String from() {

        return source.from();
    }

    /**
     * Returns the provider's message identifier, the value that makes
     * receiving idempotent.
     *
     * @return the message identifier, never blank.
     */
    public String messageId() {

        return source.messageId();
    }

    /**
     * Creates a builder for a message received on the given channel from
     * the given sender.
     *
     * @param  channel   the channel the message arrived on.
     * @param  from      the sender in the channel's own addressing.
     * @param  messageId the provider's message identifier.
     * @return           the builder.
     */
    public static Builder builder(final NotificationChannel channel, final String from, final String messageId) {

        return new Builder(channel, from, messageId);
    }

    /**
     * Builds an {@link InboundNotification}, defaulting every field a
     * provider payload may omit.
     *
     * <p>
     * Provider payloads vary widely in what they carry, so only the
     * channel, the sender, and the message identifier are required. The
     * builder lets each inbound backend fill in what its provider
     * supplied and preserves the order recipients and attachments are
     * added in.
     * </p>
     *
     * {@snippet :
     *
     * InboundNotification inbound
     *     = InboundNotification.builder(NotificationChannel.MAIL, "sender@example.com", "provider-message-id")
     *         .recipient("support@example.com")
     *         .subject("Re: Your invoice")
     *         .textBody("Thanks, received.")
     *         .build();
     * }
     *
     * @author Malcolm Rozé
     * @see    InboundNotification
     * @since  0.9.0
     */
    public static final class Builder {

        /** The channel the message arrived on. */
        private final NotificationChannel channel;

        /** The sender in the channel's own addressing. */
        private final String from;

        /** The provider's message identifier. */
        private final String messageId;

        /** The addressees, in the order they were added. */
        private final List<String> pendingRecipients = new ArrayList<>();

        /** The received attachments, in the order they were added. */
        private final List<NotificationAttachment> pendingAttachments = new ArrayList<>();

        /** The provider metadata, in insertion order. */
        private final Map<String, String> pendingMetadata = new LinkedHashMap<>();

        /** The subject or title, or {@code null} when unset. */
        private @Nullable String pendingSubject;

        /** The plain-text body. */
        private String pendingTextBody = "";

        /** The rich body, or {@code null} when unset. */
        private @Nullable String pendingHtmlBody;

        private Builder(final NotificationChannel channel, final String from, final String messageId) {

            this.channel = channel;
            this.from = from;
            this.messageId = messageId;
        }

        /**
         * Adds an addressee in the channel's own addressing.
         *
         * @param  recipient the addressee to add.
         * @return           this builder.
         */
        public Builder recipient(final String recipient) {

            pendingRecipients.add(Objects.requireNonNull(recipient, "recipient"));
            return this;
        }

        /**
         * Sets the subject or title the message carried.
         *
         * @param  value the subject, or {@code null} for none.
         * @return       this builder.
         */
        public Builder subject(final @Nullable String value) {

            pendingSubject = value;
            return this;
        }

        /**
         * Sets the plain-text body the message carried.
         *
         * @param  value the plain-text body.
         * @return       this builder.
         */
        public Builder textBody(final String value) {

            pendingTextBody = Objects.requireNonNull(value, TEXT_BODY);
            return this;
        }

        /**
         * Sets the rich body the message carried.
         *
         * @param  value the rich body, or {@code null} for none.
         * @return       this builder.
         */
        public Builder htmlBody(final @Nullable String value) {

            pendingHtmlBody = value;
            return this;
        }

        /**
         * Adds a received attachment.
         *
         * @param  attachment the attachment to add.
         * @return            this builder.
         */
        public Builder attachment(final NotificationAttachment attachment) {

            pendingAttachments.add(Objects.requireNonNull(attachment, "attachment"));
            return this;
        }

        /**
         * Adds a free-form provider metadata entry.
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
         * Builds the immutable inbound notification.
         *
         * @return the inbound notification.
         */
        public InboundNotification build() {

            return new InboundNotification(InboundSource.of(channel, from, messageId), pendingRecipients,
                pendingSubject, pendingTextBody, pendingHtmlBody, pendingAttachments, pendingMetadata);
        }
    }
}
