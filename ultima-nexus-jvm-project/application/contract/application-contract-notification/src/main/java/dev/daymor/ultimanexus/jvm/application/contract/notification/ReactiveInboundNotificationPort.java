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
 * Reactive inbound port the generated reactive receiver calls when a
 * message arrives from a channel.
 *
 * <p>
 * The reactive peer of {@link InboundNotificationPort}. An inbound
 * webhook is an HTTP input, so on the reactive stack the receiver is a
 * reactive controller and the handling it triggers must not block the
 * event loop; this port therefore returns a {@link Flow.Publisher}
 * signalling completion rather than returning once the work is done.
 * </p>
 *
 * <p>
 * The publisher emits no items and completes when the message has been
 * handled, or signals the failure that stopped it. The same idempotency
 * rule applies as on the blocking peer: the receiver skips a message
 * identifier it has already seen, so an implementation is called once
 * per distinct message.
 * </p>
 *
 * {@snippet :
 *
 * ReactiveInboundNotificationPort inboundNotificationPort = inbound -> JdkFlowAdapter
 *     .publisherToFlowPublisher(supportTicketService.recordReply(inbound.from(), inbound.textBody()));
 * }
 *
 * @author Malcolm Rozé
 * @see    InboundNotificationPort
 * @see    InboundNotification
 * @since  0.9.0
 */
@FunctionalInterface
public interface ReactiveInboundNotificationPort {

    /**
     * Handles a message received from a channel and signals completion
     * reactively.
     *
     * @param  inbound the received message, never {@code null}.
     * @return         a publisher emitting no item and completing once
     *                 the message has been handled.
     */
    Flow.Publisher<Void> onInbound(InboundNotification inbound);
}
