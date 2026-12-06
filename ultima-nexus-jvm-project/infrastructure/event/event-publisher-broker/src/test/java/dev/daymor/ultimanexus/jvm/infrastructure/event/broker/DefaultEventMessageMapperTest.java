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

package dev.daymor.ultimanexus.jvm.infrastructure.event.broker;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.adapter.serializer.BaseSerializer;
import dev.daymor.ultimanexus.jvm.application.contract.event.EntityEvent;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventMessage;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventTenantProvider;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventType;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link DefaultEventMessageMapper}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class DefaultEventMessageMapperTest {

    /** Fixed publish instant the test clock supplies. */
    private static final Instant WHEN = Instant.parse("2026-02-03T10:15:30Z");

    /** Serialized payload the fake serializer returns. */
    private static final String PAYLOAD = "serialized-payload";

    /** Routing discriminator asserted across the Identifiable cases. */
    private static final String ENTITY_TYPE_LABEL = "entityType";

    /** Reflective-id sample value. */
    private static final String PLAIN_ID = "plain-7";

    /** Sample tenant the provider reports. */
    private static final String TENANT = "acme";

    /** Clock pinned to {@link #WHEN}. */
    private final Clock clock = Clock.fixed(WHEN, ZoneOffset.UTC);

    /** Capturing fake serializer the mapper writes through. */
    private final CapturingSerializer serializer = new CapturingSerializer();

    /** Mapper under test. */
    private final DefaultEventMessageMapper mapper = new DefaultEventMessageMapper(serializer, clock);

    @Test
    void shouldFlattenIdentifiableEntityWhenMapping() {

        final UUID id = UUID.fromString("123e4567-e89b-12d3-a456-426614174000");
        final SampleEntity entity = new SampleEntity(id);

        final EventMessage message = mapper.toMessage(new SampleCreatedEvent(entity));

        assertThat(message.type()).as("type").isEqualTo(EventType.CREATED);
        assertThat(message.entityType()).as(ENTITY_TYPE_LABEL).isEqualTo("Sample");
        assertThat(message.entityId()).as("entityId").isEqualTo(id.toString());
        assertThat(message.payload()).as("payload").isEqualTo(PAYLOAD);
        assertThat(message.occurredAt()).as("occurredAt").isEqualTo(WHEN);
    }

    @Test
    void shouldSerializeTheEntitySnapshotWhenMapping() {

        final SampleEntity entity = new SampleEntity(UUID.randomUUID());

        mapper.toMessage(new SampleCreatedEvent(entity));

        assertThat(serializer.lastSerialized).as("serialized entity").isSameAs(entity);
    }

    @Test
    void shouldUseReflectiveIdWhenEntityIsNotIdentifiable() {

        final EventMessage message = mapper.toMessage(new PlainCreatedEvent(new PlainEntity(PLAIN_ID)));

        assertThat(message.entityId()).as("reflective entityId").isEqualTo(PLAIN_ID);
        assertThat(message.entityType()).as(ENTITY_TYPE_LABEL).isEqualTo("Plain");
    }

    @Test
    void shouldYieldNullStringIdWhenEntityHasNoIdAccessor() {

        final EventMessage message = mapper.toMessage(new BareCreatedEvent(new BareEntity()));

        assertThat(message.entityId()).as("missing-id entityId").isEqualTo("null");
    }

    @Test
    void shouldCarryNoTenantWhenNoProviderConfigured() {

        final EventMessage message = mapper.toMessage(new SampleCreatedEvent(new SampleEntity(UUID.randomUUID())));

        assertThat(message.tenant()).as("no tenant carried by default").isNull();
    }

    @Test
    void shouldStampPublishingTenantWhenProviderReportsOne() {

        final DefaultEventMessageMapper tenantMapper = new DefaultEventMessageMapper(serializer, clock, () -> TENANT);

        final EventMessage message
            = tenantMapper.toMessage(new SampleCreatedEvent(new SampleEntity(UUID.randomUUID())));

        assertThat(message.tenant()).as("stamped tenant").isEqualTo(TENANT);
    }

    @Test
    void shouldCarryNoTenantWhenProviderReportsNone() {

        final DefaultEventMessageMapper tenantMapper
            = new DefaultEventMessageMapper(serializer, clock, EventTenantProvider.none());

        final EventMessage message
            = tenantMapper.toMessage(new SampleCreatedEvent(new SampleEntity(UUID.randomUUID())));

        assertThat(message.tenant()).as("no-tenant provider yields null").isNull();
    }

    @Test
    void shouldRejectNullSerializerWhenConstructed() {

        assertThatThrownBy(() -> new DefaultEventMessageMapper(null)).as("null serializer rejected")
            .isInstanceOf(NullPointerException.class)
            .hasMessage("serializer");
    }

    private static final class CapturingSerializer implements BaseSerializer<String> {

        /** The most recent object passed to {@link #serialize}. */
        private @Nullable Object lastSerialized;

        @Override
        public String serialize(final @Nullable Object object) {

            lastSerialized = object;
            return PAYLOAD;
        }

        @Override
        public <T> @Nullable T deserialize(final String data, final Class<T> type) {

            return null;
        }
    }

    private record SampleEntity(UUID id) implements Identifiable<UUID> {

        @Override
        public UUID getId() {

            return id;
        }

        @Override
        public int compareTo(final Identifiable<UUID> other) {

            return id.compareTo(other.getId());
        }
    }

    private record PlainEntity(String id) {

        public String getId() {

            return id;
        }
    }

    private static final class BareEntity {

        // No id accessor — exercises the null-id reflective fallback.
    }

    private record SampleCreatedEvent(SampleEntity entity) implements EntityEvent<SampleEntity> {

        @Override
        public EventType type() {

            return EventType.CREATED;
        }
    }

    private record PlainCreatedEvent(PlainEntity entity) implements EntityEvent<PlainEntity> {

        @Override
        public EventType type() {

            return EventType.CREATED;
        }
    }

    private record BareCreatedEvent(BareEntity entity) implements EntityEvent<BareEntity> {

        @Override
        public EventType type() {

            return EventType.CREATED;
        }
    }
}
