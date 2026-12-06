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
 * Inbound port the generated receiver calls when a message arrives from
 * a channel.
 *
 * <p>
 * The mirror of {@link NotificationPort} and the notification peer of
 * the message-driven input adapter: where the outbound port is the seam
 * to a channel backend, this is the seam from one. Providers parse an
 * incoming message and post it to the generated receiver, which
 * translates the provider's payload into a neutral
 * {@link InboundNotification} and calls this port, so the use case
 * behind it is written once and serves every provider and every channel.
 * </p>
 *
 * <p>
 * The receiver acknowledges the provider as soon as the message is
 * accepted and runs the work behind this port off the request, so a slow
 * use case never causes the provider's delivery to time out and be
 * retried. Because providers retry until acknowledged, the same message
 * can arrive more than once; the receiver skips a repeat by the
 * {@link InboundNotification#messageId()} it has already seen, so an
 * implementation of this port is called once per distinct message.
 * </p>
 *
 * {@snippet :
 *
 * InboundNotificationPort inboundNotificationPort = inbound -> {
 *
 *     supportTicketService.recordReply(inbound.from(), inbound.textBody());
 * };
 * }
 *
 * @author Malcolm Rozé
 * @see    InboundNotification
 * @see    ReactiveInboundNotificationPort
 * @since  0.9.0
 */
@FunctionalInterface
public interface InboundNotificationPort {

    /**
     * Handles a message received from a channel.
     *
     * @param inbound the received message, never {@code null}.
     */
    void onInbound(InboundNotification inbound);
}
