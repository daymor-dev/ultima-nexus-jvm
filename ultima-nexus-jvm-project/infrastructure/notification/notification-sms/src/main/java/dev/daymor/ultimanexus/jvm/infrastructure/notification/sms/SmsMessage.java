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

package dev.daymor.ultimanexus.jvm.infrastructure.notification.sms;

import java.util.Objects;

import dev.daymor.ultimanexus.jvm.application.contract.notification.Notification;

/**
 * One text message as an SMS provider accepts it.
 *
 * <p>
 * The wire shape of the SMS channel, kept separate from
 * {@link Notification} so the provider contract can evolve without
 * changing the neutral notification model. The component names match the
 * parameter names the major providers share, so the record serialises
 * directly into a provider request.
 * </p>
 *
 * {@snippet :
 * SmsMessage message = new SmsMessage("+15550001111", "+15557654321", "Order 42 shipped");
 *
 * httpClientPort.send(HttpRequest.of(HttpMethod.POST, "twilio", "/Messages.json", message), Void.class);
 * }
 *
 * @param  from the originating number the message is sent from.
 * @param  to   the destination number the message is addressed to.
 * @param  body the text content of the message.
 * @author      Malcolm Rozé
 * @see         SmsNotificationSender
 * @since       0.9.0
 */
public record SmsMessage(String from, String to, String body) {

    /**
     * Canonical constructor enforcing non-null components.
     *
     * @param from the originating number the message is sent from.
     * @param to   the destination number the message is addressed to.
     * @param body the text content of the message.
     */
    public SmsMessage {

        Objects.requireNonNull(from, "from");
        Objects.requireNonNull(to, "to");
        Objects.requireNonNull(body, "body");
    }

    /**
     * Flattens a neutral notification into the single text body a
     * message carries.
     *
     * <p>
     * A text message has no subject field, so a notification that
     * carries one has it prefixed onto the body: dropping it would lose
     * the very line that says what the message is about.
     * </p>
     *
     * @param  notification the notification to flatten, never
     *                      {@code null}.
     * @return              the text content to send, never {@code null}.
     */
    public static String bodyOf(final Notification notification) {

        final String subject = notification.subject();

        if (subject == null || subject.isBlank()) {

            return notification.textBody();
        }
        return subject + System.lineSeparator() + notification.textBody();
    }
}
