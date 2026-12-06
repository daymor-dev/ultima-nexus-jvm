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
 * A domain event describing a single lifecycle change to an entity.
 *
 * <p>
 * Every published event carries an immutable snapshot of the entity
 * as it stood when the change was committed (the saved or updated
 * entity, or the entity that was removed) together with the
 * {@link EventType} that classifies the change. Consumers receive the
 * full snapshot directly, so they never need to re-query — which is
 * essential for {@code AFTER_COMMIT} delivery, where the originating
 * transaction has already closed.
 * </p>
 *
 * <p>
 * The framework emits one concrete record per entity and change kind
 * — {@code <Entity>CreatedEvent}, {@code <Entity>UpdatedEvent},
 * {@code <Entity>DeletedEvent} — each implementing this interface.
 * Generic consumers can listen on {@code EntityEvent<?>} and switch
 * on {@link #type()}; typed consumers listen on a specific record.
 * </p>
 *
 * {@snippet :
 *
 * @TransactionalEventListener
 * void onCompanyChanged(EntityEvent<Company> event) {
 *
 *     Company snapshot = event.entity();
 *
 *     if (event.type() == EventType.CREATED) {
 *
 *         searchIndex.add(snapshot);
 *     }
 * }
 * }
 *
 * @param  <E> the entity type carried by the event
 * @author     Malcolm Rozé
 * @see        EventType
 * @see        EventPublisherPort
 * @since      0.9.0
 */
public interface EntityEvent<E> {

    /**
     * Returns the immutable entity snapshot captured when the change
     * was committed.
     *
     * @return the entity at publish time, never {@code null}
     */
    E entity();

    /**
     * Returns the lifecycle change this event describes.
     *
     * @return the event type, never {@code null}
     */
    EventType type();
}
