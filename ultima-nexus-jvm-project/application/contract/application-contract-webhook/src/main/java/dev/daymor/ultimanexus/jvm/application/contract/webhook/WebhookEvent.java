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

package dev.daymor.ultimanexus.jvm.application.contract.webhook;

import java.time.Instant;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

/**
 * One domain occurrence offered to every subscriber that wants it.
 *
 * <p>
 * This is the delivery-side view of a domain event: what happened, to which
 * entity, when, and the JSON body a consumer receives. It is deliberately
 * separate from the internal event contract so that changing how events are
 * carried inside the application does not change what an external consumer
 * has integrated against.
 * </p>
 *
 * <p>
 * The {@code id} is the event's identity, not a delivery's. It stays the
 * same across every retry and across every subscriber, which is what lets a
 * consumer deduplicate: receiving the same id twice means the same
 * occurrence, delivered again.
 * </p>
 *
 * {@snippet :
 *
 * WebhookEvent event = WebhookEvent.of("evt_91c2", "Order.CREATED", EntityRef.of("Order", orderId),
 *     EventPayload.of(payloadJson, "acme"));
 * }
 *
 * @param  id         the event's stable identifier, constant across retries.
 * @param  type       the event type subscribers filter on, such as
 *                    {@code "Order.CREATED"}.
 * @param  entity     the entity instance the event concerns.
 * @param  payload    the serialized JSON body delivered to consumers.
 * @param  tenant     the tenant the event was raised in, or {@code null}.
 * @param  occurredAt when the change happened.
 * @author            Malcolm Rozé
 * @see               WebhookDispatchPort
 * @since             0.9.0
 */
public record WebhookEvent(
    String id, String type, EntityRef entity, String payload, @Nullable String tenant, Instant occurredAt) {

    /**
     * Canonical constructor enforcing the required components.
     *
     * @param id         the event identifier.
     * @param type       the event type.
     * @param entity     the entity instance concerned.
     * @param payload    the serialized JSON body.
     * @param tenant     the raising tenant, or {@code null}.
     * @param occurredAt the occurrence instant.
     */
    public WebhookEvent {

        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(entity, "entity");
        Objects.requireNonNull(payload, "payload");
        Objects.requireNonNull(occurredAt, "occurredAt");

        if (id.isBlank()) {

            throw new IllegalArgumentException("id must not be blank");
        }

        if (type.isBlank()) {

            throw new IllegalArgumentException("type must not be blank");
        }
    }

    /**
     * Creates an event that occurred now.
     *
     * @param  id      the event identifier.
     * @param  type    the event type.
     * @param  entity  the entity instance concerned.
     * @param  payload the serialized JSON body and the tenant it was raised
     *                 in.
     * @return         the event.
     */
    public static
        WebhookEvent of(final String id, final String type, final EntityRef entity, final EventPayload payload) {

        return new WebhookEvent(id, type, entity, payload.body(), payload.tenant(), Instant.now());
    }

    /**
     * Creates an event raised outside any tenant.
     *
     * @param  id     the event identifier.
     * @param  type   the event type.
     * @param  entity the entity instance concerned.
     * @param  body   the serialized JSON body.
     * @return        the event.
     */
    public static WebhookEvent of(final String id, final String type, final EntityRef entity, final String body) {

        return of(id, type, entity, EventPayload.of(body, null));
    }

    /**
     * Returns the entity type the event concerns.
     *
     * @return the entity type.
     */
    public String entityType() {

        return entity.type();
    }

    /**
     * Returns the identifier of the entity instance.
     *
     * @return the entity identifier.
     */
    public String entityId() {

        return entity.id();
    }
}
