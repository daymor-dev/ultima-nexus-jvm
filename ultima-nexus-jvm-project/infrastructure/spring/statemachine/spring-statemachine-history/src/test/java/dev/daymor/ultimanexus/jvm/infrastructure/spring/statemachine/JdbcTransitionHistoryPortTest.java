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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.statemachine;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;

import dev.daymor.ultimanexus.jvm.application.contract.statemachine.TransitionRecord;

import static org.mockito.BDDMockito.then;

/**
 * Unit tests for {@link JdbcTransitionHistoryPort}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class JdbcTransitionHistoryPortTest {

    /** The expected append statement. */
    private static final String EXPECTED_SQL
        = "INSERT INTO transition_history (entity_type, entity_id, from_state, to_state, event, occurred_at, actor) "
            + "VALUES (?, ?, ?, ?, ?, ?, ?)";

    /** The entity-type discriminator under test. */
    private static final String ENTITY_TYPE = "Order";

    /** The source state under test. */
    private static final String FROM_STATE = "DRAFT";

    /** The target state under test. */
    private static final String TO_STATE = "SUBMITTED";

    /** The event under test. */
    private static final String EVENT = "submit";

    /** The actor under test. */
    private static final String ACTOR = "alice";

    /** The mocked JDBC template. */
    @Mock
    private JdbcTemplate jdbcTemplate;

    @Test
    void shouldAppendAuditRowWhenRecordingTransition() {

        // Arrange
        final JdbcTransitionHistoryPort port = new JdbcTransitionHistoryPort(jdbcTemplate);
        final UUID entityId = UUID.randomUUID();
        final Instant occurredAt = Instant.parse("2026-06-29T10:15:30Z");
        final TransitionRecord record
            = new TransitionRecord(ENTITY_TYPE, entityId, FROM_STATE, TO_STATE, EVENT, occurredAt, ACTOR);

        // Act
        port.record(record);

        // Assert
        then(jdbcTemplate).should()
            .update(EXPECTED_SQL, ENTITY_TYPE, entityId, FROM_STATE, TO_STATE, EVENT, Timestamp.from(occurredAt),
                ACTOR);
    }
}
