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

import java.util.List;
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
 * Delivers a notification as a text message through an SMS provider's
 * REST API.
 *
 * <p>
 * The backend behind {@link NotificationChannel#SMS}. It owns no
 * transport of its own — every request goes out through the framework's
 * {@link HttpClientPort}, so the timeouts, retries, and circuit-breaking
 * configured for that client apply to text messages unchanged.
 * </p>
 *
 * <p>
 * Text messages carry neither a subject nor attachments, so a
 * notification's subject is prefixed onto the body rather than dropped,
 * and its attachments are ignored. Providers address exactly one
 * destination per request, so a notification sent to several recipients
 * becomes one request each; the send is reported as delivered only when
 * every one of them succeeded, because a caller that is told "delivered"
 * must be able to rely on it for all addressees.
 * </p>
 *
 * {@snippet :
 *
 * NotificationPort port = new SmsNotificationSender(httpClientPort, "twilio", "/Messages.json", "+15550001111");
 *
 * NotificationResult result
 *     = port.notify(Notification.of(NotificationChannel.SMS, "+15557654321", null, "Order 42 shipped"));
 * }
 *
 * @author Malcolm Rozé
 * @see    NotificationPort
 * @see    SmsMessage
 * @since  0.9.0
 */
public final class SmsNotificationSender implements NotificationPort {

    /** The lowest HTTP status that is not a success. */
    private static final int FIRST_NON_SUCCESS_STATUS = 300;

    /** The transport the provider request is issued through. */
    private final HttpClientPort httpClientPort;

    /** The logical service the provider endpoint is resolved from. */
    private final String service;

    /** The path a message is posted to. */
    private final String path;

    /** The originating number messages are sent from. */
    private final String from;

    /**
     * Creates a backend sending through the given logical service and
     * path.
     *
     * @param httpClientPort the transport the request is issued
     *                       through, never {@code null}.
     * @param service        the logical service the provider endpoint is
     *                       resolved from, never {@code null}.
     * @param path           the path a message is posted to, never
     *                       {@code null}.
     * @param from           the originating number messages are sent
     *                       from, never {@code null}.
     */
    public SmsNotificationSender(
        final HttpClientPort httpClientPort, final String service, final String path, final String from) {

        this.httpClientPort = Objects.requireNonNull(httpClientPort, "httpClientPort");
        this.service = Objects.requireNonNull(service, "service");
        this.path = Objects.requireNonNull(path, "path");
        this.from = Objects.requireNonNull(from, "from");
    }

    @Override
    public NotificationResult notify(final Notification notification) {

        Objects.requireNonNull(notification, "notification");

        final String body = SmsMessage.bodyOf(notification);
        final List<String> recipients = notification.recipients();

        for (final String recipient: recipients) {

            final NotificationResult result = sendTo(recipient, body);

            if (!result.delivered()) {

                return result;
            }
        }
        return NotificationResult.delivered(NotificationChannel.SMS, null);
    }

    private NotificationResult sendTo(final String recipient, final String body) {

        final HttpRequest request
            = HttpRequest.of(HttpMethod.POST, service, path, new SmsMessage(from, recipient, body));

        final HttpResponse<Void> response;

        try {

            response = httpClientPort.send(request, Void.class);
        } catch (final HttpClientException exception) {

            throw new NotificationException(
                "SMS notification to '" + recipient + "' through service '" + service + "' failed", exception);
        }

        if (response.status() >= FIRST_NON_SUCCESS_STATUS) {

            return NotificationResult.failed(NotificationChannel.SMS,
                "The SMS provider answered with status " + response.status() + " for recipient '" + recipient + "'");
        }
        return NotificationResult.delivered(NotificationChannel.SMS, null);
    }
}
