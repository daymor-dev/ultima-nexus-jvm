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

import java.util.EnumSet;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.event.EntityEvent;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventType;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Which entity events a trigger reacts to, and which identifier it enqueues.
 */
@DisplayName("EnrichmentTrigger")
class EnrichmentTriggerTest {

    /** The source name. */
    private static final String SOURCE = "track-tags";

    /** A track id. */
    private static final UUID ID = UUID.fromString("123e4567-e89b-12d3-a456-426614174000");

    /** A track. */
    private static final Track TRACK = new Track(ID, "Jazz night");

    /** The trigger on creation. */
    private final EnrichmentTrigger<Track> onCreate = EnrichmentTrigger.onCreate(SOURCE, Track.class, Track::id);

    @Test
    @DisplayName("should give the identifier of a created entity of its type")
    void shouldGiveTheIdWhenTheEntityIsCreated() {

        assertThat(onCreate.idFor(new Change<>(TRACK, EventType.CREATED))).contains(ID.toString());
    }

    @Test
    @DisplayName("should ignore an update unless asked to react to it")
    void shouldIgnoreAnUpdateWhenOnlyCreationIsDeclared() {

        assertThat(onCreate.idFor(new Change<>(TRACK, EventType.UPDATED))).isEmpty();
        assertThat(onCreate.alsoOn(EventType.UPDATED).idFor(new Change<>(TRACK, EventType.UPDATED)))
            .contains(ID.toString());
    }

    @Test
    @DisplayName("should ignore another entity type and an entity with no identifier")
    void shouldIgnoreTheEventWhenTheEntityDoesNotMatch() {

        assertThat(onCreate.idFor(new Change<>("not a track", EventType.CREATED))).isEmpty();
        assertThat(onCreate.idFor(new Change<>(new Track(null, "draft"), EventType.CREATED))).isEmpty();
    }

    @Test
    @DisplayName("should refuse a deletion, no event, and a source name that cannot exist")
    void shouldRefuseTheTriggerWhenItCannotEnrichAnything() {

        assertThatThrownBy(() -> onCreate.alsoOn(EventType.DELETED)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(
            () -> new EnrichmentTrigger<>(SOURCE, Track.class, Track::id, EnumSet.noneOf(EventType.class)))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> EnrichmentTrigger.onCreate("no spaces", Track.class, Track::id))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("should keep its events unmodifiable")
    void shouldKeepTheEventsUnmodifiableWhenCreated() {

        assertThat(onCreate.events()).containsExactly(EventType.CREATED);
        assertThatThrownBy(() -> onCreate.events().add(EventType.UPDATED))
            .isInstanceOf(UnsupportedOperationException.class);
    }

    /**
     * An entity.
     *
     * @param id    the identifier, none before the first save.
     * @param title the title.
     */
    private record Track(@Nullable UUID id, String title) {}

    /**
     * An entity event.
     *
     * @param <E>    the entity type.
     * @param entity the entity.
     * @param type   the change.
     */
    private record Change<E>(E entity, EventType type) implements EntityEvent<E> {}
}
