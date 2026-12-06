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

package dev.daymor.ultimanexus.jvm.infrastructure.notification.webhook;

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
 * Delivers a notification by posting it as JSON to a configured webhook
 * endpoint.
 *
 * <p>
 * The backend behind {@link NotificationChannel#WEBHOOK}: the
 * lowest-common-denominator channel and the escape hatch for any
 * provider with no first-class backend of its own. It owns no transport
 * of its own — the request goes out through the framework's
 * {@link HttpClientPort}, so timeouts, retries, and circuit-breaking
 * configured for that client apply to webhook notifications for free.
 * </p>
 *
 * <p>
 * The endpoint is addressed as a logical service resolved by the HTTP
 * client rather than an absolute URL, which is what lets the target move
 * between environments through configuration alone.
 * </p>
 *
 * {@snippet :
 *
 * NotificationPort port = new WebhookNotificationSender(httpClientPort, "notifications", "/hooks");
 *
 * NotificationResult result
 *     = port.notify(Notification.of(NotificationChannel.WEBHOOK, "team", "Deploy", "Build 42 shipped"));
 * }
 *
 * @author Malcolm Rozé
 * @see    NotificationPort
 * @see    WebhookPayload
 * @since  0.9.0
 */
public final class WebhookNotificationSender implements NotificationPort {

    /** The lowest HTTP status that is not a success. */
    private static final int FIRST_NON_SUCCESS_STATUS = 300;

    /** The transport the webhook request is issued through. */
    private final HttpClientPort httpClientPort;

    /** The logical service the endpoint is resolved from. */
    private final String service;

    /** The path the payload is posted to. */
    private final String path;

    /**
     * Creates a backend posting to the given logical service and path.
     *
     * @param httpClientPort the transport the request is issued
     *                       through, never {@code null}.
     * @param service        the logical service the endpoint is resolved
     *                       from, never {@code null}.
     * @param path           the path the payload is posted to, never
     *                       {@code null}.
     */
    public WebhookNotificationSender(final HttpClientPort httpClientPort, final String service, final String path) {

        this.httpClientPort = Objects.requireNonNull(httpClientPort, "httpClientPort");
        this.service = Objects.requireNonNull(service, "service");
        this.path = Objects.requireNonNull(path, "path");
    }

    @Override
    public NotificationResult notify(final Notification notification) {

        Objects.requireNonNull(notification, "notification");

        final HttpRequest request = HttpRequest.of(HttpMethod.POST, service, path, WebhookPayload.from(notification));

        final HttpResponse<Void> response;

        try {

            response = httpClientPort.send(request, Void.class);
        } catch (final HttpClientException exception) {

            throw new NotificationException(
                "Webhook notification to service '" + service + "' at '" + path + "' failed", exception);
        }

        if (response.status() >= FIRST_NON_SUCCESS_STATUS) {

            return NotificationResult.failed(NotificationChannel.WEBHOOK,
                "The webhook endpoint answered with status " + response.status());
        }
        return NotificationResult.delivered(NotificationChannel.WEBHOOK, null);
    }
}
