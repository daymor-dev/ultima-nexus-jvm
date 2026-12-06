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

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.springframework.jdbc.core.JdbcTemplate;

import dev.daymor.ultimanexus.jvm.application.contract.statemachine.TransitionHistoryPort;
import dev.daymor.ultimanexus.jvm.application.contract.statemachine.TransitionRecord;

/**
 * Relational {@link TransitionHistoryPort} that appends one row per
 * committed lifecycle transition to a shared {@code transition_history}
 * table.
 *
 * <p>
 * The table is a single, application-wide audit log keyed by the
 * transitioned entity's type and identifier (both carried on the
 * {@link TransitionRecord}), so every {@code @StateMachine(history = true)}
 * entity shares one append-only history rather than each generating its own
 * table. A single bean therefore serves every entity. The insert runs on the
 * caller's thread inside the transition's write transaction, so the audit row
 * commits atomically with the state change. Reads are left to the
 * application — this port only appends.
 * </p>
 *
 * {@snippet :
 *
 * TransitionHistoryPort port = new JdbcTransitionHistoryPort(jdbcTemplate);
 *
 * port.record(new TransitionRecord("Order", orderId, "DRAFT", "SUBMITTED", "submit", Instant.now(), "alice"));
 * }
 *
 * @author Malcolm Rozé
 * @see    TransitionHistoryPort
 * @since  0.9.0
 */
public final class JdbcTransitionHistoryPort implements TransitionHistoryPort {

    /** The append statement targeting the shared history table. */
    private static final String INSERT_SQL
        = "INSERT INTO transition_history (entity_type, entity_id, from_state, to_state, event, occurred_at, actor) "
            + "VALUES (?, ?, ?, ?, ?, ?, ?)";

    /** The JDBC access template. */
    private final JdbcTemplate jdbcTemplate;

    /**
     * Creates a relational history port over the application data source.
     *
     * @param template the JDBC template bound to the application data source.
     */
    @SuppressFBWarnings(
        value = "EI_EXPOSE_REP2",
        justification = "JdbcTemplate is an injected singleton shared bean, not encapsulated state.")
    public JdbcTransitionHistoryPort(final JdbcTemplate template) {

        this.jdbcTemplate = template;
    }

    @Override
    public void record(final TransitionRecord record) {

        jdbcTemplate.update(INSERT_SQL, record.entityType(), record.entityId(), record.fromState(), record.toState(),
            record.event(), Timestamp.from(record.occurredAt()), record.actor());
    }
}
