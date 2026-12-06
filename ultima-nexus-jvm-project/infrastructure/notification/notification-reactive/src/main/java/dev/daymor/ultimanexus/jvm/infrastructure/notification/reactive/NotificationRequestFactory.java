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

package dev.daymor.ultimanexus.jvm.infrastructure.notification.reactive;

import dev.daymor.ultimanexus.jvm.application.contract.http.HttpMethod;
import dev.daymor.ultimanexus.jvm.application.contract.http.HttpRequest;
import dev.daymor.ultimanexus.jvm.application.contract.notification.Notification;
import dev.daymor.ultimanexus.jvm.application.contract.notification.NotificationChannel;
import dev.daymor.ultimanexus.jvm.application.contract.notification.NotificationException;
import dev.daymor.ultimanexus.jvm.infrastructure.notification.chat.ChatMessage;
import dev.daymor.ultimanexus.jvm.infrastructure.notification.push.PushMessage;
import dev.daymor.ultimanexus.jvm.infrastructure.notification.sms.SmsMessage;
import dev.daymor.ultimanexus.jvm.infrastructure.notification.webhook.WebhookPayload;

/**
 * Builds the provider request that carries a notification to one
 * recipient on a given channel.
 *
 * <p>
 * The wire shape of each channel is reused from that channel's own
 * blocking backend rather than restated here, so the blocking and
 * reactive stacks cannot drift apart in what they put on the wire. Only
 * the channels that deliver over a provider's REST API are addressable
 * this way; mail travels over a mail transport rather than HTTP and so
 * has no request to build.
 * </p>
 *
 * {@snippet :
 *
 * HttpRequest request
 *     = NotificationRequestFactory.requestFor(notification, "#deploys", ProviderEndpoint.of("chat", "/webhook"));
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveNotificationSender
 * @since  0.9.0
 */
public final class NotificationRequestFactory {

    private NotificationRequestFactory() {

        // Not instantiable
    }

    /**
     * Builds the request delivering a notification to one recipient.
     *
     * @param  notification          the notification to deliver, never
     *                               {@code null}.
     * @param  recipient             the single recipient this request
     *                               addresses, never {@code null}.
     * @param  endpoint              where the request is sent and who it
     *                               is sent as, never {@code null}.
     * @return                       the request to issue, never
     *                               {@code null}.
     * @throws NotificationException when the channel does not deliver
     *                               over a provider REST API and so
     *                               cannot be sent this way.
     */
    public static HttpRequest requestFor(
        final Notification notification, final String recipient, final ProviderEndpoint endpoint) {

        final Object body = bodyFor(notification, recipient, endpoint.origin());

        return HttpRequest.of(HttpMethod.POST, endpoint.service(), endpoint.path(), body);
    }

    private static Object bodyFor(final Notification notification, final String recipient, final String origin) {

        final NotificationChannel channel = notification.channel();

        return switch (channel) {

            case SMS -> new SmsMessage(origin, recipient, SmsMessage.bodyOf(notification));
            case PUSH -> PushMessage.from(notification, recipient);
            case CHAT -> ChatMessage.from(notification, recipient);
            case WEBHOOK -> WebhookPayload.from(notification);
            case MAIL -> throw new NotificationException(
                "The mail channel is delivered over a mail transport rather than a provider REST API, so it cannot "
                    + "be sent reactively through the HTTP client");
        };
    }
}
