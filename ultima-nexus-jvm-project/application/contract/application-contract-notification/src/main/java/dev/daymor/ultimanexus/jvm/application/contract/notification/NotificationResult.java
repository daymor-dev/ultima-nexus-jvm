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

import java.util.Objects;

import org.jspecify.annotations.Nullable;

/**
 * The vendor-neutral outcome of one {@link NotificationPort#notify}
 * call.
 *
 * <p>
 * A send is fire-and-confirm: the result reports whether the active
 * backend accepted the notification for delivery, not whether the
 * recipient read it. {@code delivered} is therefore "handed off to the
 * provider successfully". The {@code messageId} is the provider's own
 * identifier when it returned one, which is what correlates an outbound
 * send with a later delivery receipt or an
 * {@link InboundNotification} reply.
 * </p>
 *
 * <p>
 * A failed send is reported rather than thrown when the backend can
 * distinguish a rejected recipient from a transport failure, so a
 * fan-out across several channels can report per-channel outcomes
 * instead of aborting at the first refusal. A transport failure the
 * backend cannot attribute surfaces as a
 * {@link NotificationException}.
 * </p>
 *
 * {@snippet :
 * NotificationResult result = notificationPort.notify(notification);
 *
 * if (!result.delivered()) {
 *
 *     log.warn("notification refused on {}: {}", result.channel(), result.detail());
 * }
 * }
 *
 * @param  channel   the channel the send was attempted on.
 * @param  delivered whether the backend accepted the notification for
 *                   delivery.
 * @param  messageId the provider's message identifier, or {@code null}
 *                   when the provider returned none.
 * @param  detail    the provider's explanation of the outcome, or
 *                   {@code null} when it gave none.
 * @author           Malcolm Rozé
 * @see              NotificationPort
 * @since            0.9.0
 */
public record NotificationResult(
    NotificationChannel channel, boolean delivered, @Nullable String messageId, @Nullable String detail) {

    /**
     * Canonical constructor enforcing a non-null channel.
     *
     * @param channel   the channel the send was attempted on.
     * @param delivered whether the backend accepted the notification.
     * @param messageId the provider's message identifier, or
     *                  {@code null}.
     * @param detail    the provider's explanation, or {@code null}.
     */
    public NotificationResult {

        Objects.requireNonNull(channel, "channel");
    }

    /**
     * Creates a successful result carrying the provider's message
     * identifier.
     *
     * @param  channel   the channel the notification was delivered on.
     * @param  messageId the provider's message identifier, or
     *                   {@code null} when it returned none.
     * @return           the delivered result.
     */
    public static NotificationResult delivered(final NotificationChannel channel, final @Nullable String messageId) {

        return new NotificationResult(channel, true, messageId, null);
    }

    /**
     * Creates a failed result carrying the provider's explanation.
     *
     * @param  channel the channel the send was attempted on.
     * @param  detail  the provider's explanation of the refusal.
     * @return         the failed result.
     */
    public static NotificationResult failed(final NotificationChannel channel, final String detail) {

        return new NotificationResult(channel, false, null, detail);
    }
}
