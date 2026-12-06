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

import dev.daymor.ultimanexus.jvm.application.contract.http.HttpClientException;
import dev.daymor.ultimanexus.jvm.application.contract.http.HttpClientPort;
import dev.daymor.ultimanexus.jvm.application.contract.http.HttpMethod;
import dev.daymor.ultimanexus.jvm.application.contract.http.HttpRequest;
import dev.daymor.ultimanexus.jvm.application.contract.http.HttpResponse;
import dev.daymor.ultimanexus.jvm.application.contract.notification.Notification;
import dev.daymor.ultimanexus.jvm.application.contract.notification.NotificationChannel;
import dev.daymor.ultimanexus.jvm.application.contract.notification.NotificationException;
import dev.daymor.ultimanexus.jvm.application.contract.notification.NotificationPort;
import dev.daymor.ultimanexus.jvm.application.contract.notification.NotificationResult;

/**
 * Delivers a notification as a message posted to a team-chat provider's
 * incoming-webhook endpoint.
 *
 * <p>
 * The backend behind {@link NotificationChannel#CHAT}. It owns no
 * transport of its own — every request goes out through the framework's
 * {@link HttpClientPort}, so the timeouts, retries, and circuit-breaking
 * configured for that client apply to chat messages unchanged.
 * </p>
 *
 * <p>
 * A recipient is a conversation — a channel or a direct-message target —
 * rather than a person, and chat messages carry no attachments, so a
 * notification's attachments are ignored while its subject is prefixed
 * onto the text rather than dropped. One request addresses one
 * conversation, so a notification sent to several becomes one request
 * each; the send is reported as delivered only when every one of them
 * succeeded, because a caller that is told "delivered" must be able to
 * rely on it for all addressees.
 * </p>
 *
 * {@snippet :
 *
 * NotificationPort port = new ChatNotificationSender(httpClientPort, "chat", "/webhook");
 *
 * NotificationResult result
 *     = port.notify(Notification.of(NotificationChannel.CHAT, "#deploys", "Deploy", "Build 42 shipped"));
 * }
 *
 * @author Malcolm Rozé
 * @see    NotificationPort
 * @see    ChatMessage
 * @since  0.9.0
 */
public final class ChatNotificationSender implements NotificationPort {

    /** The lowest HTTP status that is not a success. */
    private static final int FIRST_NON_SUCCESS_STATUS = 300;

    /** The transport the provider request is issued through. */
    private final HttpClientPort httpClientPort;

    /** The logical service the provider endpoint is resolved from. */
    private final String service;

    /** The path a message is posted to. */
    private final String path;

    /**
     * Creates a backend posting through the given logical service and
     * path.
     *
     * @param httpClientPort the transport the request is issued
     *                       through, never {@code null}.
     * @param service        the logical service the provider endpoint is
     *                       resolved from, never {@code null}.
     * @param path           the path a message is posted to, never
     *                       {@code null}.
     */
    public ChatNotificationSender(final HttpClientPort httpClientPort, final String service, final String path) {

        this.httpClientPort = Objects.requireNonNull(httpClientPort, "httpClientPort");
        this.service = Objects.requireNonNull(service, "service");
        this.path = Objects.requireNonNull(path, "path");
    }

    @Override
    public NotificationResult notify(final Notification notification) {

        Objects.requireNonNull(notification, "notification");

        for (final String conversation: notification.recipients()) {

            final NotificationResult result = sendTo(ChatMessage.from(notification, conversation), conversation);

            if (!result.delivered()) {

                return result;
            }
        }
        return NotificationResult.delivered(NotificationChannel.CHAT, null);
    }

    private NotificationResult sendTo(final ChatMessage message, final String conversation) {

        final HttpRequest request = HttpRequest.of(HttpMethod.POST, service, path, message);

        final HttpResponse<Void> response;

        try {

            response = httpClientPort.send(request, Void.class);
        } catch (final HttpClientException exception) {

            throw new NotificationException(
                "Chat notification to '" + conversation + "' through service '" + service + "' failed", exception);
        }

        if (response.status() >= FIRST_NON_SUCCESS_STATUS) {

            return NotificationResult.failed(NotificationChannel.CHAT,
                "The chat provider answered with status "
                    + response.status()
                    + " for conversation '"
                    + conversation
                    + "'");
        }
        return NotificationResult.delivered(NotificationChannel.CHAT, null);
    }
}
