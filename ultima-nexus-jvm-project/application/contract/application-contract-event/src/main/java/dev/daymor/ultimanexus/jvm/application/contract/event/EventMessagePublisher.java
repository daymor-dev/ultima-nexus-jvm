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

package dev.daymor.ultimanexus.jvm.application.contract.event;

/**
 * Sends an already-serialized {@link EventMessage} to an external
 * delivery backend.
 *
 * <p>
 * Distinct from {@link EventPublisherPort}, which takes a live
 * {@link EntityEvent} and serializes it on the way out. This port
 * takes the flattened wire shape directly, so a relay that has already
 * persisted the serialized form — the transactional outbox — can
 * forward it to the broker without re-touching the original entity.
 * The broker publishers implement both ports: {@code publish} maps then
 * sends, {@code send} sends a message that was mapped earlier.
 * </p>
 *
 * {@snippet :
 * EventMessagePublisher broker = ...;
 * EventMessage message = outboxRow.toMessage();
 * broker.send(message);
 * }
 *
 * @author Malcolm Rozé
 * @see    EventMessage
 * @see    EventPublisherPort
 * @since  0.9.0
 */
@FunctionalInterface
public interface EventMessagePublisher {

    /**
     * Sends a serialized message to the active delivery backend.
     *
     * @param message the serialized message to send, never
     *                {@code null}.
     */
    void send(EventMessage message);
}
