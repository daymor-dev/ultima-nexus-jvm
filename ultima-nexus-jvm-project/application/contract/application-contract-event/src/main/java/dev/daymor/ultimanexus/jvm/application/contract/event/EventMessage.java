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

import java.time.Instant;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

/**
 * The vendor-neutral, serialized wire shape every external delivery
 * backend shares.
 *
 * <p>
 * An {@link EntityEvent} carries a live entity snapshot; an external
 * backend (Kafka, RabbitMQ, an outbox table) cannot transmit that
 * object directly, so the {@link EventMessageMapper} flattens it into
 * this record once — serializing the entity through the application's
 * chosen serializer — and every broker module then routes the same
 * shape. {@link #entityType()} is the routing discriminator (topic /
 * exchange), {@link #entityId()} the ordering key (partition /
 * message key), and {@link #payload()} the serialized entity exactly
 * as the application's serializer produced it.
 * </p>
 *
 * <p>
 * Pure data with no Spring, broker-client, or serializer types — only
 * {@code java.*}. This keeps the contract layer free of any delivery
 * dependency, so a backend module depends on the message shape without
 * dragging in the framework's persistence or web stack.
 * </p>
 *
 * <p>
 * {@link #tenant()} is optional metadata, not part of the entity
 * payload: when the publishing thread runs under a tenant the framework
 * stamps the tenant id onto the message so a consumer in another process
 * can re-establish the tenant before handling the change. It is
 * {@code null} when no tenant was active. Carrying the tenant as a
 * sibling field rather than folding it into {@link #payload()} keeps the
 * entity schema unchanged and lets a backend route or filter on tenant
 * without deserializing the body.
 * </p>
 *
 * {@snippet :
 * EventMessage message
 *     = new EventMessage(EventType.CREATED, "Company", "a1b2c3", "{\"name\":\"Acme\"}", Instant.now());
 *
 * kafkaTemplate.send(topicPrefix + message.entityType(), message.entityId(), message.payload());
 * }
 *
 * @param  type       the lifecycle change this message describes.
 * @param  entityType the entity's canonical name — the topic / exchange
 *                    routing discriminator.
 * @param  entityId   the stringified entity id — the partition /
 *                    ordering key.
 * @param  payload    the entity serialized by the application's chosen
 *                    serializer.
 * @param  occurredAt the instant the originating change was published.
 * @param  tenant     the tenant id the change was published under, or
 *                    {@code null} when no tenant was active.
 * @author            Malcolm Rozé
 * @see               EventMessageMapper
 * @see               EntityEvent
 * @since             0.9.0
 */
public record EventMessage(
    EventType type, String entityType, String entityId, String payload, Instant occurredAt, @Nullable String tenant) {

    /**
     * Canonical constructor rejecting null components — every field
     * except {@link #tenant()} is load-bearing for routing or delivery.
     *
     * @param type       the lifecycle change this message describes.
     * @param entityType the entity's canonical name.
     * @param entityId   the stringified entity id.
     * @param payload    the serialized entity.
     * @param occurredAt the publish instant.
     * @param tenant     the tenant id, or {@code null} when none.
     */
    public EventMessage {

        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(entityType, "entityType");
        Objects.requireNonNull(entityId, "entityId");
        Objects.requireNonNull(payload, "payload");
        Objects.requireNonNull(occurredAt, "occurredAt");
    }

    /**
     * Convenience constructor for a message with no tenant — equivalent
     * to passing {@code null} for {@link #tenant()}.
     *
     * @param type       the lifecycle change this message describes.
     * @param entityType the entity's canonical name.
     * @param entityId   the stringified entity id.
     * @param payload    the serialized entity.
     * @param occurredAt the publish instant.
     */
    public EventMessage(
        final EventType type, final String entityType, final String entityId, final String payload,
        final Instant occurredAt) {

        this(type, entityType, entityId, payload, occurredAt, null);
    }
}
