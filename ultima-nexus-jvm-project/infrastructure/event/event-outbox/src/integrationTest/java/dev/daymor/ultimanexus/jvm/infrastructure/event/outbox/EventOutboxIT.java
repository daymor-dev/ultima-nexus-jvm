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

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.PlatformTransactionManager;
import org.testcontainers.postgresql.PostgreSQLContainer;

import dev.daymor.ultimanexus.jvm.adapter.serializer.BaseSerializer;
import dev.daymor.ultimanexus.jvm.application.contract.event.EntityEvent;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventMessage;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventMessagePublisher;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventPublisherPort;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventType;
import dev.daymor.ultimanexus.jvm.infrastructure.event.broker.DefaultEventMessageMapper;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Testcontainers integration test proving the outbox round-trip
 * against a real PostgreSQL database: a published event is persisted to
 * {@code un_event_outbox}, and the {@link OutboxRelay} forwards it to a
 * capturing delegate and marks the row processed.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class EventOutboxIT {

    /** DDL provisioning the outbox table the framework does not ship. */
    private static final String CREATE_TABLE_SQL = "CREATE TABLE IF NOT EXISTS un_event_outbox ("
        + "id VARCHAR(36) PRIMARY KEY, event_type VARCHAR(32) NOT NULL, entity_type VARCHAR(255) NOT NULL, "
        + "entity_id VARCHAR(255) NOT NULL, payload TEXT NOT NULL, occurred_at TIMESTAMP WITH TIME ZONE NOT NULL, "
        + "processed_at TIMESTAMP WITH TIME ZONE, attempts INTEGER NOT NULL DEFAULT 0)";

    /** Counts the rows still awaiting delivery. */
    private static final String COUNT_UNPROCESSED_SQL
        = "SELECT COUNT(*) FROM un_event_outbox WHERE processed_at IS NULL";

    /** Batch size large enough to drain every test row in one pass. */
    private static final int BATCH_SIZE = 100;

    /** PostgreSQL container shared across the test methods. */
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:alpine");

    /** JDBC template over the live container. */
    private JdbcTemplate jdbcTemplate;

    /** Transaction manager the relay drains under. */
    private PlatformTransactionManager transactionManager;

    /** Delegate capturing every forwarded message. */
    private CapturingDelegate delegate;

    @BeforeAll
    static void startContainer() {

        POSTGRES.start();
    }

    @AfterAll
    static void stopContainer() {

        POSTGRES.stop();
    }

    @BeforeEach
    void setUp() {

        final DriverManagerDataSource dataSource
            = new DriverManagerDataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
        jdbcTemplate = new JdbcTemplate(dataSource);
        transactionManager = new DataSourceTransactionManager(dataSource);
        jdbcTemplate.execute(CREATE_TABLE_SQL);
        jdbcTemplate.update("DELETE FROM un_event_outbox");
        delegate = new CapturingDelegate();
    }

    @Test
    void shouldPersistEventToOutboxTableWhenPublishing() {

        final EventPublisherPort publisher = new EventOutboxPublisher(jdbcTemplate, mapper());

        publisher.publish(new OrderCreatedEvent(new OrderRecord("order-1")));

        final Integer count = jdbcTemplate.queryForObject(COUNT_UNPROCESSED_SQL, Integer.class);
        assertThat(count).as("unprocessed rows").isEqualTo(1);
    }

    @Test
    void shouldForwardAndMarkProcessedWhenRelayDrains() {

        final EventPublisherPort publisher = new EventOutboxPublisher(jdbcTemplate, mapper());
        publisher.publish(new OrderCreatedEvent(new OrderRecord("order-2")));
        final OutboxRelay relay = new OutboxRelay(jdbcTemplate, transactionManager, delegate, BATCH_SIZE);

        final int forwarded = relay.drain();

        assertThat(forwarded).as("forwarded count").isEqualTo(1);
        assertThat(delegate.captured).as("captured payloads").hasSize(1);
        assertThat(delegate.captured.getFirst().payload()).as("captured payload").isEqualTo("serialized:order-2");
        final Integer unprocessed = jdbcTemplate.queryForObject(COUNT_UNPROCESSED_SQL, Integer.class);
        assertThat(unprocessed).as("remaining unprocessed rows").isZero();
    }

    @Test
    void shouldNotRedeliverAlreadyProcessedRowsWhenRelayDrainsTwice() {

        final EventPublisherPort publisher = new EventOutboxPublisher(jdbcTemplate, mapper());
        publisher.publish(new OrderCreatedEvent(new OrderRecord("order-3")));
        final OutboxRelay relay = new OutboxRelay(jdbcTemplate, transactionManager, delegate, BATCH_SIZE);
        relay.drain();

        final int secondDrain = relay.drain();

        assertThat(secondDrain).as("second drain count").isZero();
        assertThat(delegate.captured).as("captured payloads after two drains").hasSize(1);
    }

    private static DefaultEventMessageMapper mapper() {

        return new DefaultEventMessageMapper(new PrefixSerializer());
    }

    private record OrderRecord(String id) {

        public String getId() {

            return id;
        }
    }

    private record OrderCreatedEvent(OrderRecord entity) implements EntityEvent<OrderRecord> {

        @Override
        public EventType type() {

            return EventType.CREATED;
        }
    }

    private static final class CapturingDelegate implements EventMessagePublisher {

        /** Every message forwarded to this delegate, in order. */
        private final List<EventMessage> captured = new ArrayList<>();

        @Override
        public void send(final EventMessage message) {

            captured.add(message);
        }
    }

    private static final class PrefixSerializer implements BaseSerializer<String> {

        @Override
        public String serialize(final @Nullable Object object) {

            return "serialized:" + ((OrderRecord) object).id();
        }

        @Override
        public <T> @Nullable T deserialize(final String data, final Class<T> type) {

            return null;
        }
    }
}
