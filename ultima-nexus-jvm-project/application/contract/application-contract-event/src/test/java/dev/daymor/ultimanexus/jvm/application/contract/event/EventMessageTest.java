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

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link EventMessage} and {@link EventMessageMapper}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class EventMessageTest {

    /** Fixed publish instant. */
    private static final Instant WHEN = Instant.parse("2026-01-01T00:00:00Z");

    /** Sample routing discriminator. */
    private static final String ENTITY_TYPE = "Company";

    /** Sample stringified id. */
    private static final String ENTITY_ID = "id-1";

    /** Sample serialized payload. */
    private static final String PAYLOAD = "{\"name\":\"Acme\"}";

    /** Empty JSON document used where the payload content is irrelevant. */
    private static final String EMPTY_JSON = "{}";

    /** Routing discriminator the sample mapper emits. */
    private static final String SAMPLE = "Sample";

    /** Entity snapshot the sample mapper flattens. */
    private static final String SAMPLE_ENTITY = "entity-7";

    @Test
    void shouldExposeAllComponentsWhenConstructed() {

        final EventMessage message = new EventMessage(EventType.CREATED, ENTITY_TYPE, ENTITY_ID, PAYLOAD, WHEN);

        assertThat(message.type()).as("message type").isEqualTo(EventType.CREATED);
        assertThat(message.entityType()).as("message entityType").isEqualTo(ENTITY_TYPE);
        assertThat(message.entityId()).as("message entityId").isEqualTo(ENTITY_ID);
        assertThat(message.payload()).as("message payload").isEqualTo(PAYLOAD);
        assertThat(message.occurredAt()).as("message occurredAt").isEqualTo(WHEN);
    }

    @Test
    void shouldRejectNullTypeWhenConstructed() {

        assertThatThrownBy(() -> new EventMessage(null, ENTITY_TYPE, ENTITY_ID, EMPTY_JSON, WHEN))
            .as("null type rejected")
            .isInstanceOf(NullPointerException.class)
            .hasMessage("type");
    }

    @Test
    void shouldRejectNullEntityTypeWhenConstructed() {

        assertThatThrownBy(() -> new EventMessage(EventType.UPDATED, null, ENTITY_ID, EMPTY_JSON, WHEN))
            .as("null entityType rejected")
            .isInstanceOf(NullPointerException.class)
            .hasMessage("entityType");
    }

    @Test
    void shouldRejectNullEntityIdWhenConstructed() {

        assertThatThrownBy(() -> new EventMessage(EventType.UPDATED, ENTITY_TYPE, null, EMPTY_JSON, WHEN))
            .as("null entityId rejected")
            .isInstanceOf(NullPointerException.class)
            .hasMessage("entityId");
    }

    @Test
    void shouldRejectNullPayloadWhenConstructed() {

        assertThatThrownBy(() -> new EventMessage(EventType.UPDATED, ENTITY_TYPE, ENTITY_ID, null, WHEN))
            .as("null payload rejected")
            .isInstanceOf(NullPointerException.class)
            .hasMessage("payload");
    }

    @Test
    void shouldRejectNullOccurredAtWhenConstructed() {

        assertThatThrownBy(() -> new EventMessage(EventType.UPDATED, ENTITY_TYPE, ENTITY_ID, EMPTY_JSON, null))
            .as("null occurredAt rejected")
            .isInstanceOf(NullPointerException.class)
            .hasMessage("occurredAt");
    }

    @Test
    void shouldFlattenEventWhenMapperImplementsContract() {

        final EventMessageMapper mapper = new SampleMapper();

        final EventMessage message = mapper.toMessage(new SampleCreatedEvent(SAMPLE_ENTITY));

        assertThat(message.entityType()).as("mapped entityType").isEqualTo(SAMPLE);
        assertThat(message.entityId()).as("mapped entityId").isEqualTo(SAMPLE_ENTITY);
        assertThat(message.type()).as("mapped type").isEqualTo(EventType.CREATED);
    }

    private static final class SampleMapper implements EventMessageMapper {

        @Override
        public <E> EventMessage toMessage(final EntityEvent<E> event) {

            return new EventMessage(event.type(), SAMPLE, String.valueOf(event.entity()), PAYLOAD, WHEN);
        }
    }

    private record SampleCreatedEvent(String entity) implements EntityEvent<String> {

        @Override
        public EventType type() {

            return EventType.CREATED;
        }
    }
}
