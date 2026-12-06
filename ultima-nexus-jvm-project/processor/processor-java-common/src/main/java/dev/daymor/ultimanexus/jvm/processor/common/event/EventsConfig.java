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

package dev.daymor.ultimanexus.jvm.processor.common.event;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;

/**
 * Resolved per-entity domain-event configuration read from the
 * {@code @Events} annotation on a CRUD-enabled source type.
 *
 * <p>
 * Drives the generator's event work: which lifecycle changes publish
 * an event ({@link #operations()}), the transaction phase consumers
 * are bound to ({@link #phase()}), and the delivery-reliability flags
 * ({@link #outbox()}, {@link #async()}). {@link #disabled()} is the
 * inert default returned when {@code @Events} is absent — the
 * zero-annotation baseline publishes nothing.
 * </p>
 *
 * {@snippet :
 * EventsConfig config = SourceEventsConfigReader.read(sourceType, environment);
 *
 * if (config.publishes(EventOperation.CREATED)) {
 *
 *     // emit the CreatedEvent record + weave a publish call into save()
 * }
 * }
 *
 * @param  enabled    whether the entity carries {@code @Events}.
 * @param  operations the lifecycle changes that publish an event,
 *                    iteration-stable.
 * @param  phase      the transaction phase events are delivered at.
 * @param  outbox     whether reliable outbox delivery is requested
 *                    (acted on by the outbox backend).
 * @param  async      whether asynchronous delivery is requested; the
 *                    framework ships the dedicated event executor an
 *                    off-thread listener references rather than
 *                    generating the listener itself.
 * @author            Malcolm Rozé
 * @see               dev.daymor.ultimanexus.jvm.processor.common.event.SourceEventsConfigReader
 * @see               dev.daymor.ultimanexus.jvm.annotation.Events
 * @since             0.9.0
 */
public record EventsConfig(
    boolean enabled, Set<EventOperation> operations, EventDeliveryPhase phase, boolean outbox, boolean async) {

    /**
     * Canonical constructor copying the operation set into an
     * iteration-stable, unmodifiable {@link EnumSet}.
     *
     * @param enabled    whether the entity carries {@code @Events}.
     * @param operations the lifecycle changes that publish an event.
     * @param phase      the transaction phase events are delivered at.
     * @param outbox     whether reliable outbox delivery is requested.
     * @param async      whether asynchronous delivery is requested.
     */
    public EventsConfig {

        Objects.requireNonNull(operations, "operations");
        Objects.requireNonNull(phase, "phase");

        if (operations.isEmpty()) {

            operations = Collections.unmodifiableSet(EnumSet.noneOf(EventOperation.class));
        } else {

            operations = Collections.unmodifiableSet(EnumSet.copyOf(operations));
        }
    }

    /**
     * Returns the inert configuration used when {@code @Events} is
     * absent — disabled, publishing no operation.
     *
     * @return the disabled event configuration, never {@code null}.
     */
    public static EventsConfig disabled() {

        return new EventsConfig(false, EnumSet.noneOf(EventOperation.class), EventDeliveryPhase.AFTER_COMMIT, false,
            false);
    }

    /**
     * Returns whether the entity publishes an event for the given
     * lifecycle change.
     *
     * @param  operation the lifecycle change to test.
     * @return           {@code true} when enabled and the operation is
     *                   in the publish set.
     */
    public boolean publishes(final EventOperation operation) {

        return enabled && operations.contains(operation);
    }

    /**
     * Returns whether the entity publishes any event at all.
     *
     * @return {@code true} when enabled and at least one operation
     *         publishes.
     */
    public boolean publishesAny() {

        return enabled && !operations.isEmpty();
    }
}
