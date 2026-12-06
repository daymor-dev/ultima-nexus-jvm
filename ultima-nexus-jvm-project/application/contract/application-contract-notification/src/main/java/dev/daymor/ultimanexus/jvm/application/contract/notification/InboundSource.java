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

import java.util.Objects;

/**
 * The provider envelope identifying where an
 * {@link InboundNotification} came from.
 *
 * <p>
 * Every inbound message carries two separable halves: who sent it and
 * how it is identified — this envelope — and what it said, which is the
 * body, subject, and attachments. Keeping the envelope its own type lets
 * the deduplication that guards receiving take the identity alone,
 * without the message content it does not look at.
 * </p>
 *
 * <p>
 * The {@code messageId} is required because it is what makes receiving
 * idempotent: providers retry a webhook delivery until it is
 * acknowledged, so the same message arriving twice must be recognised
 * and skipped rather than processed again. A provider that supplies no
 * identifier of its own has one derived by its inbound backend.
 * </p>
 *
 * {@snippet :
 * InboundSource source = InboundSource.of(NotificationChannel.MAIL, "sender@example.com", "provider-message-id");
 *
 * if (!alreadyProcessed(source.messageId())) {
 *
 *     process(source);
 * }
 * }
 *
 * @param  channel   the channel the message arrived on.
 * @param  from      the sender in the channel's own addressing.
 * @param  messageId the provider's message identifier, used to make
 *                   receiving idempotent; never blank.
 * @author           Malcolm Rozé
 * @see              InboundNotification
 * @since            0.9.0
 */
public record InboundSource(NotificationChannel channel, String from, String messageId) {

    /**
     * Canonical constructor enforcing non-null components and a non-blank
     * message identifier.
     *
     * @param  channel                  the channel the message arrived
     *                                  on.
     * @param  from                     the sender.
     * @param  messageId                the provider's message
     *                                  identifier.
     * @throws IllegalArgumentException when the message identifier is
     *                                  blank, since receiving could then
     *                                  not be made idempotent.
     */
    public InboundSource {

        Objects.requireNonNull(channel, "channel");
        Objects.requireNonNull(from, "from");
        Objects.requireNonNull(messageId, "messageId");

        if (messageId.isBlank()) {

            throw new IllegalArgumentException("An inbound notification requires a message identifier");
        }
    }

    /**
     * Creates an envelope from its channel, sender, and message
     * identifier.
     *
     * @param  channel   the channel the message arrived on.
     * @param  from      the sender in the channel's own addressing.
     * @param  messageId the provider's message identifier.
     * @return           the envelope.
     */
    public static InboundSource of(final NotificationChannel channel, final String from, final String messageId) {

        return new InboundSource(channel, from, messageId);
    }
}
