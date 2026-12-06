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

import java.util.Objects;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.event.EventType;

/**
 * The vendor-neutral change a subscriber receives over a live change
 * feed.
 *
 * <p>
 * One committed write produces one {@code ChangeEvent}: it names the
 * {@code entityType} that changed, the {@code entityId} that changed, the
 * {@link EventType kind} of change, and — for a create or update — an
 * optional {@code payload} snapshot the client can render without a
 * follow-up fetch. A delete carries no payload, only the id, so a client
 * knows which row to drop. The shape is transport-neutral: an SSE
 * endpoint, a WebSocket endpoint, and the framework's own frontend all
 * consume the same record.
 * </p>
 *
 * <p>
 * The {@code entityId} is carried as a {@link String} so the feed stays
 * neutral over the id type (UUID, long, composite key rendered as text)
 * and serializes uniformly on the wire.
 * </p>
 *
 * {@snippet :
 * ChangeEvent event = ChangeEvent.of("Order", "019f8d62-74b2-7941-8ace-2fa3ae1b7cfa", EventType.UPDATED, orderDto);
 *
 * if (event.kind() == EventType.DELETED) {
 *
 *     dropRow(event.entityId());
 * } else {
 *
 *     upsertRow(event.entityId(), event.payload());
 * }
 * }
 *
 * @param  entityType the simple name of the entity that changed, never
 *                    {@code null}.
 * @param  entityId   the identifier of the entity that changed, rendered
 *                    as text, never {@code null}.
 * @param  kind       the lifecycle change this event describes, never
 *                    {@code null}.
 * @param  payload    the entity snapshot for a create or update, or
 *                    {@code null} for a delete or when the feed omits
 *                    payloads.
 * @author            Malcolm Rozé
 * @see               EventType
 * @see               ChangeFeedPort
 * @since             0.9.0
 */
public record ChangeEvent(String entityType, String entityId, EventType kind, @Nullable Object payload) {

    /**
     * Creates a change event, rejecting a {@code null} type, id, or
     * kind.
     *
     * @param entityType the entity simple name.
     * @param entityId   the entity identifier as text.
     * @param kind       the lifecycle change.
     * @param payload    the entity snapshot, or {@code null}.
     */
    public ChangeEvent {

        Objects.requireNonNull(entityType, "entityType");
        Objects.requireNonNull(entityId, "entityId");
        Objects.requireNonNull(kind, "kind");
    }

    /**
     * Creates a change event carrying a payload snapshot.
     *
     * @param  entityType the entity simple name.
     * @param  entityId   the entity identifier as text.
     * @param  kind       the lifecycle change.
     * @param  payload    the entity snapshot, or {@code null}.
     * @return            the change event.
     */
    public static ChangeEvent of(
        final String entityType, final String entityId, final EventType kind, final @Nullable Object payload) {

        return new ChangeEvent(entityType, entityId, kind, payload);
    }

    /**
     * Creates a payload-free change event — the shape a delete takes,
     * carrying only the id of the removed entity.
     *
     * @param  entityType the entity simple name.
     * @param  entityId   the entity identifier as text.
     * @param  kind       the lifecycle change.
     * @return            the change event with no payload.
     */
    public static ChangeEvent of(final String entityType, final String entityId, final EventType kind) {

        return new ChangeEvent(entityType, entityId, kind, null);
    }
}
