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

package dev.daymor.ultimanexus.jvm.infrastructure.event.outbox;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;

import dev.daymor.ultimanexus.jvm.application.contract.event.EntityEvent;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventMessage;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventMessageMapper;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventType;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;

/**
 * Unit tests for {@link EventOutboxPublisher}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class EventOutboxPublisherTest {

    /** Stringified entity id the message carries. */
    private static final String ENTITY_ID = "id-1";

    /** Serialized payload the message carries. */
    private static final String PAYLOAD = "payload";

    /** Entity type the message carries. */
    private static final String ENTITY_TYPE = "Company";

    /** Mock JDBC template the publisher persists through. */
    @Mock
    private JdbcTemplate jdbcTemplate;

    /** Mock mapper flattening events to messages. */
    @Mock
    private EventMessageMapper mapper;

    @Test
    void shouldInsertUnprocessedRowWhenPublishing() {

        final EventOutboxPublisher publisher = new EventOutboxPublisher(jdbcTemplate, mapper);
        final SampleCreatedEvent event = new SampleCreatedEvent("snapshot");
        final Instant when = Instant.parse("2026-01-01T00:00:00Z");
        final EventMessage message = new EventMessage(EventType.CREATED, ENTITY_TYPE, ENTITY_ID, PAYLOAD, when);
        given(mapper.toMessage(event)).willReturn(message);

        publisher.publish(event);

        final OffsetDateTime expectedOccurredAt = when.atOffset(ZoneOffset.UTC);
        then(jdbcTemplate).should()
            .update(any(String.class), any(String.class), eq("CREATED"), eq(ENTITY_TYPE), eq(ENTITY_ID), eq(PAYLOAD),
                eq(expectedOccurredAt));
    }

    @Test
    void shouldRejectNullTemplateWhenConstructed() {

        assertThatThrownBy(() -> new EventOutboxPublisher(null, mapper)).as("null template rejected")
            .isInstanceOf(NullPointerException.class)
            .hasMessage("jdbcTemplate");
    }

    @Test
    void shouldRejectNullMapperWhenConstructed() {

        assertThatThrownBy(() -> new EventOutboxPublisher(jdbcTemplate, null)).as("null mapper rejected")
            .isInstanceOf(NullPointerException.class)
            .hasMessage("mapper");
    }

    private record SampleCreatedEvent(String entity) implements EntityEvent<String> {

        @Override
        public EventType type() {

            return EventType.CREATED;
        }
    }
}
