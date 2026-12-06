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
 * The delivery channel a {@link Notification} is carried over.
 *
 * <p>
 * The notification surface is channel-neutral: one
 * {@link NotificationPort} carries a neutral {@link Notification}, and
 * every channel named here is a pluggable backend selected per send and
 * configured per environment. Adding a channel means adding a backend
 * behind the same port, never a second unrelated port.
 * </p>
 *
 * <p>
 * Channels differ in the fields they honour. Mail is the richest,
 * carrying a subject, both bodies, and attachments; SMS carries only the
 * text body; push carries a title and body plus the metadata as its data
 * payload; chat renders the body with the backend's own formatting; and
 * the webhook channel posts the whole notification as JSON. A backend
 * ignores what its channel has no concept of rather than failing.
 * </p>
 *
 * {@snippet :
 *
 * Notification notification
 *     = Notification.of(NotificationChannel.MAIL, "user@example.com", "Welcome", "Thanks for signing up");
 *
 * NotificationResult result = notificationPort.notify(notification);
 * }
 *
 * @author Malcolm Rozé
 * @see    Notification
 * @see    NotificationPort
 * @since  0.9.0
 */
public enum NotificationChannel {

    /**
     * Electronic mail — the richest channel, carrying a subject, an HTML
     * and a text body, and attachments.
     */
    MAIL,

    /**
     * Text messaging. The text body is delivered as-is; the subject and
     * attachments do not apply.
     */
    SMS,

    /**
     * Mobile or web push, carrying the subject as the title, the text
     * body, and the metadata as the data payload.
     */
    PUSH,

    /**
     * Team chat. The body is rendered by the chat backend's own
     * formatting.
     */
    CHAT,

    /**
     * A generic outbound webhook that posts the neutral notification as
     * JSON to a configured URL — the lowest-common-denominator channel
     * and the escape hatch for a provider with no first-class backend.
     */
    WEBHOOK
}
