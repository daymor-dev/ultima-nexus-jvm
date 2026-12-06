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

import java.util.concurrent.Flow;

/**
 * Reactive outbound port the generated reactive output adapter calls to
 * deliver a notification without blocking.
 *
 * <p>
 * The reactive peer of {@link NotificationPort}: instead of returning
 * the outcome directly it returns a {@link Flow.Publisher} that emits
 * the single {@link NotificationResult} once the backend has accepted
 * the notification, so a reactive write never blocks the event loop
 * waiting on a mail server or a provider API. Backends built on a
 * reactive HTTP transport map onto this natively; a blocking backend
 * such as SMTP is wrapped on a bounded scheduler by its infrastructure
 * adapter, never by the caller.
 * </p>
 *
 * <p>
 * The publisher emits exactly one result and then completes. Streaming
 * progress is deliberately not modelled: a send is fire-and-confirm, so
 * there is no intermediate state between "submitted" and "accepted" for
 * a backend to report.
 * </p>
 *
 * {@snippet :
 * ReactiveNotificationPort notificationPort = ...;
 * Notification notification
 *     = Notification.of(NotificationChannel.MAIL, "user@example.com", "Welcome", "Thanks for signing up");
 *
 * Flow.Publisher<NotificationResult> result = notificationPort.notify(notification);
 * }
 *
 * @author Malcolm Rozé
 * @see    NotificationPort
 * @see    Notification
 * @since  0.9.0
 */
@FunctionalInterface
public interface ReactiveNotificationPort {

    /**
     * Delivers the notification over its channel and emits the outcome
     * reactively.
     *
     * @param  notification the notification to deliver, never
     *                      {@code null}.
     * @return              a publisher emitting the single outcome on
     *                      completion, or signalling
     *                      {@link NotificationException} when the send
     *                      fails with a transport error.
     */
    Flow.Publisher<NotificationResult> notify(Notification notification);
}
