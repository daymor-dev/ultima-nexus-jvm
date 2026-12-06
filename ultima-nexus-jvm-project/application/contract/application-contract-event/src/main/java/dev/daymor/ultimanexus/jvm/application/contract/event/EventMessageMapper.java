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
 * The single seam that flattens a live {@link EntityEvent} into the
 * serialized, vendor-neutral {@link EventMessage} every external
 * delivery backend transmits.
 *
 * <p>
 * This is where the entity snapshot is serialized — through the
 * application's chosen serializer — and where its id and canonical
 * name are extracted for routing. Broker modules (Kafka, RabbitMQ) and
 * the outbox relay depend only on this interface, never on the
 * serializer or the entity's persistence shape, so the mapping is
 * written once and reused by every backend.
 * </p>
 *
 * {@snippet :
 * EventMessageMapper mapper = ...;
 * EventMessage message = mapper.toMessage(new CompanyCreatedEvent(savedCompany));
 * brokerTemplate.send(message.entityType(), message.entityId(), message.payload());
 * }
 *
 * @author Malcolm Rozé
 * @see    EventMessage
 * @see    EventPublisherPort
 * @since  0.9.0
 */
@FunctionalInterface
public interface EventMessageMapper {

    /**
     * Flattens a domain event into its serialized wire shape.
     *
     * @param  event the entity event to convert, never {@code null}.
     * @param  <E>   the entity type carried by the event.
     * @return       the serialized, routable message, never
     *               {@code null}.
     */
    <E> EventMessage toMessage(EntityEvent<E> event);
}
