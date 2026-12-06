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

package dev.daymor.ultimanexus.jvm.infrastructure.notification.chat;

import java.util.Objects;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.notification.Notification;

/**
 * One message as a team-chat provider's incoming webhook accepts it.
 *
 * <p>
 * The wire shape of the chat channel, kept separate from
 * {@link Notification} so the provider contract can evolve without
 * changing the neutral notification model. The plain text is always
 * present because chat providers use it as the notification preview and
 * the fallback for clients that cannot render markup, while the rich
 * body travels beside it for the clients that can.
 * </p>
 *
 * {@snippet :
 * ChatMessage message = ChatMessage.from(notification, "#deploys");
 *
 * httpClientPort.send(HttpRequest.of(HttpMethod.POST, "chat", "/webhook", message), Void.class);
 * }
 *
 * @param  channel  the conversation the message is delivered to.
 * @param  text     the plain text used as the preview and fallback.
 * @param  richText the rich body, or {@code null} when the notification
 *                  carried none.
 * @author          Malcolm Rozé
 * @see             ChatNotificationSender
 * @since           0.9.0
 */
public record ChatMessage(String channel, String text, @Nullable String richText) {

    /**
     * Canonical constructor enforcing non-null required components.
     *
     * @param channel  the conversation the message is delivered to.
     * @param text     the plain text used as the preview and fallback.
     * @param richText the rich body, or {@code null}.
     */
    public ChatMessage {

        Objects.requireNonNull(channel, "channel");
        Objects.requireNonNull(text, "text");
    }

    /**
     * Converts a neutral notification into the message sent to one
     * conversation.
     *
     * <p>
     * A chat message has no subject field, so a notification that
     * carries one has it prefixed onto the text: dropping it would lose
     * the very line that says what the message is about.
     * </p>
     *
     * @param  notification the notification to convert, never
     *                      {@code null}.
     * @param  conversation the conversation the message is delivered to,
     *                      never {@code null}.
     * @return              the message to post, never {@code null}.
     */
    public static ChatMessage from(final Notification notification, final String conversation) {

        final String subject = notification.subject();
        final String text;

        if (subject == null || subject.isBlank()) {

            text = notification.textBody();
        } else {

            text = subject + System.lineSeparator() + notification.textBody();
        }
        return new ChatMessage(conversation, text, notification.htmlBody());
    }
}
