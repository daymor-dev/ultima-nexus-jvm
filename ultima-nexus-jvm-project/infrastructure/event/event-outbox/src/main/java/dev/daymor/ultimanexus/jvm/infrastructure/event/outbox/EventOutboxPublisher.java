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

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Objects;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;

import dev.daymor.ultimanexus.jvm.application.contract.event.EntityEvent;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventMessage;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventMessageMapper;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventPublisherPort;

/**
 * Transactional-outbox {@link EventPublisherPort} that persists each
 * domain event to the {@code un_event_outbox} table instead of sending
 * it to a broker directly.
 *
 * <p>
 * Because the insert runs inside the active write transaction, the
 * event row is committed atomically with the data change it describes —
 * the dual-write problem is eliminated. A separate {@link OutboxRelay}
 * later forwards unprocessed rows to the broker, giving at-least-once
 * delivery without a distributed transaction.
 * </p>
 *
 * <p>
 * The {@code un_event_outbox} table is provisioned by
 * {@link OutboxSchemaInitializer}, registered only when the outbox backend is
 * selected, so the table is created exactly when it is needed and never for a
 * broker-backed application. The DDL is idempotent, so an application that
 * provisions the table through its own migrations keeps that schema. A portable
 * ANSI DDL is:
 * </p>
 *
 * {@snippet lang=sql:
 * CREATE TABLE un_event_outbox (
 *     id           VARCHAR(36)  PRIMARY KEY,
 *     event_type   VARCHAR(32)  NOT NULL,
 *     entity_type  VARCHAR(255) NOT NULL,
 *     entity_id    VARCHAR(255) NOT NULL,
 *     payload      CLOB         NOT NULL,
 *     occurred_at  TIMESTAMP    NOT NULL,
 *     processed_at TIMESTAMP,
 *     attempts     INTEGER      NOT NULL DEFAULT 0
 * );
 * }
 *
 * <p>
 * On PostgreSQL substitute {@code TEXT} for {@code CLOB} and
 * {@code TIMESTAMP WITH TIME ZONE} for {@code TIMESTAMP}; on most other
 * engines {@code CLOB} (or {@code VARCHAR(MAX)}) is appropriate.
 * </p>
 *
 * {@snippet :
 * JdbcTemplate jdbc = new JdbcTemplate(dataSource);
 * EventPublisherPort publisher = new EventOutboxPublisher(jdbc, mapper);
 * publisher.publish(new CompanyCreatedEvent(savedCompany));
 * }
 *
 * @author Malcolm Rozé
 * @see    OutboxRelay
 * @see    EventPublisherPort
 * @since  0.9.0
 */
public final class EventOutboxPublisher implements EventPublisherPort {

    /** Inserts a fresh, unprocessed outbox row for a serialized event. */
    private static final String INSERT_SQL = "INSERT INTO un_event_outbox "
        + "(id, event_type, entity_type, entity_id, payload, occurred_at, processed_at, attempts) "
        + "VALUES (?, ?, ?, ?, ?, ?, NULL, 0)";

    /** The JDBC operations template used to persist outbox rows. */
    private final JdbcTemplate jdbcTemplate;

    /** Mapper flattening an event into its serialized wire shape. */
    private final EventMessageMapper mapper;

    /**
     * Creates an outbox publisher persisting through the given
     * template.
     *
     * @param jdbcTemplate the configured JDBC operations template,
     *                     never {@code null}.
     * @param mapper       the event-to-message mapper, never
     *                     {@code null}.
     */
    public EventOutboxPublisher(final JdbcTemplate jdbcTemplate, final EventMessageMapper mapper) {

        this.jdbcTemplate = Objects.requireNonNull(jdbcTemplate, "jdbcTemplate");
        this.mapper = Objects.requireNonNull(mapper, "mapper");
    }

    @Override
    public <E> void publish(final EntityEvent<E> event) {

        final EventMessage message = mapper.toMessage(event);
        final OffsetDateTime occurredAt = message.occurredAt().atOffset(ZoneOffset.UTC);

        jdbcTemplate.update(INSERT_SQL, UUID.randomUUID().toString(), message.type().name(), message.entityType(),
            message.entityId(), message.payload(), occurredAt);
    }
}
