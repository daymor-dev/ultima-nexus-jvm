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

package dev.daymor.ultimanexus.jvm.application.contract.changefeed;

/**
 * The inbound seam the framework pushes a committed {@link ChangeEvent}
 * into, fanning it out to every live subscriber of the matching feed.
 *
 * <p>
 * One implementation sits between the domain-event stream and the
 * connected clients: the framework's event bridge translates each
 * committed {@code EntityEvent} into a neutral {@link ChangeEvent} and
 * calls {@link #publish(ChangeEvent)}; the same implementation is the
 * {@link ChangeFeedPort} a subscriber connects to, so a publish reaches
 * every open subscription for that entity type. Separating the two
 * directions behind one bean keeps the producer (the event bridge) and
 * the consumer (the transport endpoint) decoupled — neither imports the
 * other.
 * </p>
 *
 * {@snippet :
 * ChangeFeedPublisher publisher = ...;
 * publisher.publish(ChangeEvent.of("Order", orderId, EventType.UPDATED, orderDto));
 * }
 *
 * @author Malcolm Rozé
 * @see    ChangeFeedPort
 * @see    ChangeEvent
 * @since  0.9.0
 */
@FunctionalInterface
public interface ChangeFeedPublisher {

    /**
     * Fans a committed change out to every live subscriber of the
     * matching feed.
     *
     * <p>
     * A publish with no matching subscriber is a no-op — the feed is
     * broadcast, so an event fired while nobody listens is simply
     * dropped, never buffered.
     * </p>
     *
     * @param event the change to broadcast, never {@code null}.
     */
    void publish(ChangeEvent event);

    /**
     * Fans a committed change out to the live subscribers entitled to read
     * the changed row.
     *
     * <p>
     * The default drops the audience and delegates to
     * {@link #publish(ChangeEvent)}, which is right for a backend that
     * serves no owned entity. A backend that does must override it and
     * deliver the change only to the subscriptions whose
     * {@link ChangeFeedRequest#permits(ChangeAudience)} admits it.
     * </p>
     *
     * @param event    the change to broadcast, never {@code null}.
     * @param audience who the changed row belongs to, never {@code null}.
     */
    default void publish(final ChangeEvent event, final ChangeAudience audience) {

        publish(event);
    }
}
