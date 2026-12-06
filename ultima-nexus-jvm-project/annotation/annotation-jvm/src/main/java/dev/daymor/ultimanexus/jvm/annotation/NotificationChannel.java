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

package dev.daymor.ultimanexus.jvm.annotation;

/**
 * The delivery channel a notification is sent over.
 *
 * <p>
 * The notification surface is channel-neutral: one
 * {@code NotificationPort} carries a neutral notification, and each
 * channel named here is a pluggable backend selected per send and
 * configured per environment. A single write may fan out to several
 * channels. Adding a channel means adding a backend behind the same
 * port, never a second unrelated port.
 * </p>
 *
 * {@snippet :
 * @SendNotification(channels = {
 *     NotificationChannel.MAIL, NotificationChannel.SMS
 * })
 * public record Welcome(@Nullable UUID id, String email, String phone) {}
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public enum NotificationChannel {

    /**
     * Electronic mail — the richest channel, carrying a subject, HTML
     * and text bodies, and attachments.
     */
    MAIL,

    /**
     * Text messaging. The body is plain text and attachments do not
     * apply.
     */
    SMS,

    /**
     * Mobile or web push, carrying a title, a body, and a data payload.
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
