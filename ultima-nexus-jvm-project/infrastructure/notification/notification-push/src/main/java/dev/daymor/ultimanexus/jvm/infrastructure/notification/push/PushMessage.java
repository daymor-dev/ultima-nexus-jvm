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

package dev.daymor.ultimanexus.jvm.infrastructure.notification.push;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

import dev.daymor.ultimanexus.jvm.application.contract.notification.Notification;

/**
 * One push message as a device-messaging provider accepts it.
 *
 * <p>
 * The wire shape of the push channel, kept separate from
 * {@link Notification} so the provider contract can evolve without
 * changing the neutral notification model. The envelope splits the
 * visible alert from the silent data payload, which is the division
 * every major provider draws: the title and body are what the device
 * displays, while the data entries are handed to the application without
 * being shown.
 * </p>
 *
 * {@snippet :
 * PushMessage message = PushMessage.from(notification, "device-registration-token");
 *
 * httpClientPort.send(HttpRequest.of(HttpMethod.POST, "push", "/messages:send", message), Void.class);
 * }
 *
 * @param  token the device registration token the message is addressed
 *               to.
 * @param  title the alert title the device displays.
 * @param  body  the alert body the device displays.
 * @param  data  the silent payload handed to the application.
 * @author       Malcolm Rozé
 * @see          PushNotificationSender
 * @since        0.9.0
 */
public record PushMessage(String token, String title, String body, Map<String, String> data) {

    /**
     * Canonical constructor enforcing non-null components and a
     * defensive order-preserving copy of the data payload.
     *
     * @param token the device registration token.
     * @param title the alert title the device displays.
     * @param body  the alert body the device displays.
     * @param data  the silent payload handed to the application.
     */
    public PushMessage {

        Objects.requireNonNull(token, "token");
        Objects.requireNonNull(title, "title");
        Objects.requireNonNull(body, "body");
        Objects.requireNonNull(data, "data");

        data = Collections.unmodifiableMap(new LinkedHashMap<>(data));
    }

    /**
     * Converts a neutral notification into the message sent to one
     * device.
     *
     * <p>
     * A push alert always shows a title, so a notification that carries
     * no subject falls back to an empty one rather than leaving the
     * provider to reject the request for a missing field.
     * </p>
     *
     * @param  notification the notification to convert, never
     *                      {@code null}.
     * @param  token        the device registration token the message is
     *                      addressed to, never {@code null}.
     * @return              the message to post, never {@code null}.
     */
    public static PushMessage from(final Notification notification, final String token) {

        final String subject = notification.subject();
        final String title;

        if (subject == null) {

            title = "";
        } else {

            title = subject;
        }
        return new PushMessage(token, title, notification.textBody(), notification.metadata());
    }
}
