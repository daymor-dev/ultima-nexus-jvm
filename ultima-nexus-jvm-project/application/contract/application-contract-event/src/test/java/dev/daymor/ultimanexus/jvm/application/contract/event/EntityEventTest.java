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

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link EntityEvent} and the event enums.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class EntityEventTest {

    @Test
    void shouldCarrySnapshotAndTypeWhenRecordImplementsContract() {

        final String snapshot = "company-a";

        final EntityEvent<String> event = new SampleCreatedEvent(snapshot);

        assertThat(event.entity()).isEqualTo(snapshot);
        assertThat(event.type()).isEqualTo(EventType.CREATED);
    }

    @Test
    void shouldExposeAllLifecycleTypesWhenEnumeratingEventType() {

        assertThat(EventType.values()).containsExactly(EventType.CREATED, EventType.UPDATED, EventType.DELETED,
            EventType.TRANSITIONED);
    }

    @Test
    void shouldExposeAllPhasesWhenEnumeratingEventPhase() {

        assertThat(EventPhase.values()).containsExactly(EventPhase.AFTER_COMMIT, EventPhase.BEFORE_COMMIT,
            EventPhase.AFTER_ROLLBACK, EventPhase.AFTER_COMPLETION);
    }

    @Test
    void shouldForwardEventToFunctionalPublisherWhenPublished() {

        final List<EntityEvent<?>> captured = new ArrayList<>();
        final EventPublisherPort publisher = new CapturingPublisher(captured);
        final SampleCreatedEvent event = new SampleCreatedEvent("dept-1");

        publisher.publish(event);

        assertThat(captured).containsExactly(event);
    }

    private record SampleCreatedEvent(String entity) implements EntityEvent<String> {

        @Override
        public EventType type() {

            return EventType.CREATED;
        }
    }

    private record CapturingPublisher(List<EntityEvent<?>> captured) implements EventPublisherPort {

        @Override
        public <E> void publish(final EntityEvent<E> event) {

            captured.add(event);
        }
    }
}
