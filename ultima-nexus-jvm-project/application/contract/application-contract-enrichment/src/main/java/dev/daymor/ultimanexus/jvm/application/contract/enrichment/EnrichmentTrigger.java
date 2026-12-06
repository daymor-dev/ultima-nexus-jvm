/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.application.contract.enrichment;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Pattern;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.event.EntityEvent;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventType;

/**
 * Enqueues the enrichment of a row as soon as a generated service creates it, or optionally changes it.
 *
 * <p>
 * Declaring one as a bean is what turns the trigger on; without one, rows wait for the next sweep. The trigger reacts
 * to the entity events of an entity annotated with {@code @Events} once the write has committed, and enqueues the row
 * through the same path as {@link ReactiveEnrichmentQueuePort}: a row that already has a value is skipped, a row
 * already queued is not queued twice, and the quota allowance is respected. A trigger that is lost (the process stops
 * between the commit and the enqueue) costs latency only, because the row still lacks its value and the next sweep
 * finds it.
 * </p>
 *
 * {@snippet :
 *
 * @Bean
 * EnrichmentTrigger<Track> trackTagsOnCreate() {
 *
 *     return EnrichmentTrigger.onCreate("track-tags", Track.class, Track::id);
 * }
 * }
 *
 * @param  <E>        the entity type.
 * @param  source     the name of the enrichment source the row is enqueued for.
 * @param  entityType the entity whose events start the enrichment.
 * @param  idOf       the identifier of the row in the source, from the entity; its {@code toString()} is used, and a
 *                    {@code null} identifier enqueues nothing.
 * @param  events     the changes that enqueue the row: {@link EventType#CREATED}, {@link EventType#UPDATED} or
 *                    {@link EventType#TRANSITIONED}, never {@link EventType#DELETED}.
 * @author            Malcolm Rozé
 * @since             0.9.0
 */
public record EnrichmentTrigger<E>(
    String source, Class<E> entityType, Function<? super E, ? extends @Nullable Object> idOf, Set<EventType> events) {

    /** The names a source may have. */
    private static final Pattern NAME
        = Pattern.compile("[A-Za-z0-9._-]{1," + EnrichmentDefinition.MAX_NAME_LENGTH + "}");

    /**
     * Validates the trigger.
     *
     * @param source     the source name.
     * @param entityType the entity type.
     * @param idOf       the identifier of the row.
     * @param events     the changes that enqueue the row, not empty.
     */
    public EnrichmentTrigger {

        Objects.requireNonNull(entityType, "entityType");
        Objects.requireNonNull(idOf, "idOf");

        if (!NAME.matcher(Objects.requireNonNull(source, "source")).matches()) {

            throw new IllegalArgumentException(
                "source must match [A-Za-z0-9._-]{1," + EnrichmentDefinition.MAX_NAME_LENGTH + "}");
        }

        if (events.isEmpty()) {

            throw new IllegalArgumentException("a trigger reacts to at least one event type");
        }

        if (events.contains(EventType.DELETED)) {

            throw new IllegalArgumentException("a deleted row has nothing left to enrich");
        }
        events = Collections.unmodifiableSet(EnumSet.copyOf(events));
    }

    /**
     * A trigger that enqueues a row when it is created.
     *
     * {@snippet :
     *
     * EnrichmentTrigger<Track> trigger = EnrichmentTrigger.onCreate("track-tags", Track.class, Track::id);
     * }
     *
     * @param  <E>        the entity type.
     * @param  source     the source name.
     * @param  entityType the entity type.
     * @param  idOf       the identifier of the row.
     * @return            the trigger.
     */
    public static <E> EnrichmentTrigger<E> onCreate(
        final String source, final Class<E> entityType, final Function<? super E, ? extends @Nullable Object> idOf) {

        return new EnrichmentTrigger<>(source, entityType, idOf, EnumSet.of(EventType.CREATED));
    }

    /**
     * Returns a copy that also enqueues the row on another change, for a value that may be pending again after an
     * update; the source's {@code stillPending} decides whether it is.
     *
     * {@snippet :
     *
     * EnrichmentTrigger<Track> trigger
     *     = EnrichmentTrigger.onCreate("track-tags", Track.class, Track::id).alsoOn(EventType.UPDATED);
     * }
     *
     * @param  event the change, not {@link EventType#DELETED}.
     * @return       the adjusted trigger.
     */
    public EnrichmentTrigger<E> alsoOn(final EventType event) {

        final Set<EventType> more = EnumSet.copyOf(events);

        more.add(Objects.requireNonNull(event, "event"));
        return new EnrichmentTrigger<>(source, entityType, idOf, more);
    }

    /**
     * Returns the identifier to enqueue for an event, if this trigger reacts to it.
     *
     * {@snippet :
     *
     * Optional<String> id = trigger.idFor(new TrackCreatedEvent(track));
     * }
     *
     * @param  event the entity event.
     * @return       the identifier; empty for another entity, another change, or an entity with no identifier.
     */
    public Optional<String> idFor(final EntityEvent<?> event) {

        final Object entity = event.entity();

        if (!events.contains(event.type()) || !entityType.isInstance(entity)) {

            return Optional.empty();
        }
        return Optional.ofNullable(idOf.apply(entityType.cast(entity))).map(Object::toString);
    }
}
