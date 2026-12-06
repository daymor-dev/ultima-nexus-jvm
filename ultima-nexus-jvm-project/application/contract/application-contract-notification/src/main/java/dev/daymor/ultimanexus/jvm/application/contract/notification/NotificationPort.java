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

/**
 * Outbound port the generated output adapter calls to deliver a
 * notification.
 *
 * <p>
 * The single seam between the framework's notification output adapter
 * and whichever channel backend is active. One port carries every
 * channel: the {@link Notification#channel()} selects the backend, so a
 * mail send and an SMS send are the same call with a different channel.
 * The generated adapter depends only on this port, so adding or swapping
 * a channel backend never touches generated code — exactly as
 * {@code HttpClientPort} decouples the HTTP adapter from its client.
 * </p>
 *
 * <p>
 * A send is fire-and-confirm: the returned {@link NotificationResult}
 * reports whether the backend accepted the notification for delivery,
 * not whether the recipient read it. Delivery receipts arrive later
 * through the inbound direction, correlated by
 * {@link NotificationResult#messageId()}.
 * </p>
 *
 * <p>
 * A store-keeping write runs the send after its transaction commits, so
 * a notification never fires for a write that rolled back.
 * </p>
 *
 * {@snippet :
 * NotificationPort notificationPort = ...;
 * Notification notification
 *     = Notification.of(NotificationChannel.MAIL, "user@example.com", "Welcome", "Thanks for signing up");
 *
 * NotificationResult result = notificationPort.notify(notification);
 * }
 *
 * @author Malcolm Rozé
 * @see    Notification
 * @see    NotificationResult
 * @see    ReactiveNotificationPort
 * @since  0.9.0
 */
@FunctionalInterface
public interface NotificationPort {

    /**
     * Delivers the notification over its channel and returns the
     * outcome.
     *
     * @param  notification          the notification to deliver,
     *                               never {@code null}.
     * @return                       the outcome of the send, never
     *                               {@code null}.
     * @throws NotificationException when the send fails with a
     *                               transport error the backend
     *                               cannot attribute to the
     *                               notification itself.
     */
    NotificationResult notify(Notification notification);
}
