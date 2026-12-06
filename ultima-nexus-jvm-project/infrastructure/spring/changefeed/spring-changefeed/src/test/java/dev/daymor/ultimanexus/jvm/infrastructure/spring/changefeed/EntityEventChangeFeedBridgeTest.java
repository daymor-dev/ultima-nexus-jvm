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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.changefeed;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.changefeed.ChangeAudience;
import dev.daymor.ultimanexus.jvm.application.contract.changefeed.ChangeEvent;
import dev.daymor.ultimanexus.jvm.application.contract.changefeed.ChangeFeedPublisher;
import dev.daymor.ultimanexus.jvm.application.contract.event.EntityEvent;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventType;
import dev.daymor.ultimanexus.jvm.application.contract.security.EntityOwnershipContribution;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipRegistry;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link EntityEventChangeFeedBridge} verifying the
 * {@code EntityEvent} to {@code ChangeEvent} mapping, id extraction, and
 * the payload-free delete.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class EntityEventChangeFeedBridgeTest {

    /** A sample entity attribute value. */
    private static final String NAME = "acme";

    /** The property holding the owner. */
    private static final String NAME_PROPERTY = "name";

    /** The domain type name a subscriber follows, once the generated suffix is stripped. */
    private static final String SAMPLE_TYPE = "Sample";

    /** Captured changes the bridge published. */
    private final List<ChangeEvent> published = new ArrayList<>();

    /** The capturing publisher the bridge forwards to. */
    private final ChangeFeedPublisher publisher = published::add;

    /** The bridge under test. */
    private final EntityEventChangeFeedBridge bridge = new EntityEventChangeFeedBridge(publisher);

    @Test
    void shouldMapUpdateToChangeEventCarryingThePayload() {

        final UUID id = UUID.randomUUID();
        final Sample entity = new Sample(id, NAME);

        bridge.onEntityEvent(new SampleEvent(entity, EventType.UPDATED));

        assertThat(published).singleElement().satisfies(change -> {

            assertThat(change.entityType()).isEqualTo(SAMPLE_TYPE);
            assertThat(change.entityId()).isEqualTo(id.toString());
            assertThat(change.kind()).isEqualTo(EventType.UPDATED);
            assertThat(change.payload()).isSameAs(entity);
        });
    }

    @Test
    void shouldStripTheEntitySuffixSoTheTypeMatchesTheSubscribedDomainName() {

        final UUID id = UUID.randomUUID();
        final SampleEntity entity = new SampleEntity(id);

        bridge.onEntityEvent(new SampleEntityEvent(entity, EventType.CREATED));

        assertThat(publishedType()).isEqualTo(SAMPLE_TYPE);
    }

    @Test
    void shouldStripTheModelSuffixSoTheTypeMatchesTheSubscribedDomainName() {

        final UUID id = UUID.randomUUID();
        final SampleModel entity = new SampleModel(id);

        bridge.onEntityEvent(new SampleModelEvent(entity, EventType.CREATED));

        assertThat(publishedType()).isEqualTo(SAMPLE_TYPE);
    }

    private String publishedType() {

        assertThat(published).hasSize(1);
        return published.getFirst().entityType();
    }

    @Test
    void shouldAttributeAnOwnedEntitysChangeToItsOwner() {

        final List<ChangeAudience> audiences = new ArrayList<>();
        final ChangeFeedPublisher recording = new ChangeFeedPublisher() {

            @Override
            public void publish(final ChangeEvent event) {

                published.add(event);
            }

            @Override
            public void publish(final ChangeEvent event, final ChangeAudience audience) {

                published.add(event);
                audiences.add(audience);
            }
        };
        final OwnershipRegistry registry = OwnershipRegistry.of(List.of(new EntityOwnershipContribution() {

            @Override
            public String entityName() {

                return SAMPLE_TYPE;
            }

            @Override
            public OwnershipPolicy policy() {

                return OwnershipPolicy.direct(NAME_PROPERTY, NAME_PROPERTY, List.of(), true, "");
            }
        }));

        new EntityEventChangeFeedBridge(recording, () -> registry)
            .onEntityEvent(new SampleEvent(new Sample(UUID.randomUUID(), NAME), EventType.CREATED));

        assertThat(audiences).singleElement().satisfies(audience -> {

            assertThat(audience.owner()).isEqualTo(NAME);
            assertThat(audience.published()).isFalse();
            assertThat(audience.attributed()).isTrue();
            assertThat(audience.id()).as("the row identity a read grant opens").isNotNull();
        });
    }

    @Test
    void shouldMapDeleteToPayloadFreeChangeEvent() {

        final UUID id = UUID.randomUUID();

        bridge.onEntityEvent(new SampleEvent(new Sample(id, NAME), EventType.DELETED));

        assertThat(published).singleElement().satisfies(change -> {

            assertThat(change.kind()).isEqualTo(EventType.DELETED);
            assertThat(change.payload()).isNull();
            assertThat(change.entityId()).isEqualTo(id.toString());
        });
    }

    private record Sample(@Nullable UUID id, String name) implements Identifiable<UUID> {

        @Override
        public @Nullable UUID getId() {

            return id;
        }

        @Override
        public int compareTo(final Identifiable<UUID> other) {

            return Objects.compare(id, other.getId(), Comparator.nullsFirst(Comparator.naturalOrder()));
        }
    }

    private record SampleEvent(Sample entity, EventType type) implements EntityEvent<Sample> {}

    private record SampleEntity(@Nullable UUID id) implements Identifiable<UUID> {

        @Override
        public @Nullable UUID getId() {

            return id;
        }

        @Override
        public int compareTo(final Identifiable<UUID> other) {

            return Objects.compare(id, other.getId(), Comparator.nullsFirst(Comparator.naturalOrder()));
        }
    }

    private record SampleEntityEvent(SampleEntity entity, EventType type) implements EntityEvent<SampleEntity> {}

    private record SampleModel(@Nullable UUID id) implements Identifiable<UUID> {

        @Override
        public @Nullable UUID getId() {

            return id;
        }

        @Override
        public int compareTo(final Identifiable<UUID> other) {

            return Objects.compare(id, other.getId(), Comparator.nullsFirst(Comparator.naturalOrder()));
        }
    }

    private record SampleModelEvent(SampleModel entity, EventType type) implements EntityEvent<SampleModel> {}
}
