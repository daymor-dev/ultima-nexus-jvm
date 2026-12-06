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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.saga.jpa;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import dev.daymor.ultimanexus.jvm.application.contract.saga.SagaLogPort;
import dev.daymor.ultimanexus.jvm.application.contract.saga.SagaRecord;
import dev.daymor.ultimanexus.jvm.application.contract.saga.SagaStatus;
import dev.daymor.ultimanexus.jvm.application.contract.saga.SagaStepKind;
import dev.daymor.ultimanexus.jvm.application.contract.saga.SagaStepRecord;
import dev.daymor.ultimanexus.jvm.application.contract.saga.StepStatus;

/**
 * A saga log persisting each execution to the shared {@code saga_log}
 * tables.
 *
 * <p>
 * What makes saga recovery real. Every transition is written before the
 * coordinator acts on it, so a process that dies mid-transaction leaves
 * behind an accurate record of which steps took effect — the one thing a
 * restarted application needs to decide whether to finish the saga or
 * unwind it.
 * </p>
 *
 * <p>
 * Each write runs in its own transaction, deliberately. A saga step
 * usually runs inside a business transaction of its own, and if the log
 * write joined it then a rollback would erase the record of the very step
 * whose effects reached another service and cannot be rolled back with
 * it. Recording independently keeps the log honest about what actually
 * happened.
 * </p>
 *
 * {@snippet :
 *
 * SagaLogPort log = new JdbcSagaLog(jdbcTemplate);
 *
 * SagaCoordinatorPort coordinator = new DefaultSagaCoordinator(log);
 * }
 *
 * @author Malcolm Rozé
 * @see    SagaLogPort
 * @see    SagaLogSchemaInitializer
 * @since  0.9.0
 */
public class JdbcSagaLog implements SagaLogPort {

    /** Updates the execution row, when one already exists. */
    private static final String UPDATE_SAGA = "UPDATE saga_log SET status = ?, ended_at = ? WHERE saga_id = ?";

    /** Inserts the execution row. */
    private static final String INSERT_SAGA
        = "INSERT INTO saga_log (saga_id, saga_name, status, started_at, ended_at) VALUES (?, ?, ?, ?, ?)";

    /** Updates one step row, when one already exists. */
    private static final String UPDATE_STEP
        = "UPDATE saga_log_step SET status = ?, failure = ? WHERE saga_id = ? AND step_position = ?";

    /** Inserts one step row. */
    private static final String INSERT_STEP
        = """
          INSERT INTO saga_log_step (saga_id, step_position, step_name, step_kind, status, failure)
          VALUES (?, ?, ?, ?, ?, ?)
          """;

    /** Reads one execution row. */
    private static final String SELECT_SAGA
        = "SELECT saga_id, saga_name, status, started_at, ended_at FROM saga_log WHERE saga_id = ?";

    /** Reads the executions that have not finished. */
    private static final String SELECT_RUNNING = """
                                                 SELECT saga_id, saga_name, status, started_at, ended_at
                                                 FROM saga_log
                                                 WHERE status IN ('RUNNING', 'COMPENSATING')
                                                 ORDER BY started_at
                                                 """;

    /**
     * Reads the most recent executions.
     *
     * <p>
     * Uses the SQL-standard {@code FETCH FIRST} rather than
     * {@code LIMIT}, so the log works on any database the application
     * runs rather than only the one it was developed against.
     * </p>
     */
    private static final String SELECT_RECENT = """
                                                SELECT saga_id, saga_name, status, started_at, ended_at
                                                FROM saga_log
                                                ORDER BY started_at DESC
                                                FETCH FIRST ? ROWS ONLY
                                                """;

    /** Reads one execution's steps, in declaration order. */
    private static final String SELECT_STEPS = """
                                               SELECT step_name, step_kind, status, failure
                                               FROM saga_log_step
                                               WHERE saga_id = ?
                                               ORDER BY step_position
                                               """;

    /** The name of the status column, shared by both tables. */
    private static final String STATUS_COLUMN = "status";

    /** How the log talks to the database. */
    private final JdbcTemplate jdbcTemplate;

    /**
     * Creates a log writing through the given template.
     *
     * @param jdbcTemplate the application's JDBC template, never
     *                     {@code null}.
     */
    public JdbcSagaLog(final JdbcTemplate jdbcTemplate) {

        this.jdbcTemplate = Objects.requireNonNull(jdbcTemplate, "jdbcTemplate");
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void save(final SagaRecord record) {

        Objects.requireNonNull(record, "record");

        final int updated
            = jdbcTemplate.update(UPDATE_SAGA, record.status().name(), endedTimestamp(record), record.sagaId());

        if (updated == 0) {

            jdbcTemplate.update(INSERT_SAGA, record.sagaId(), record.sagaName(), record.status().name(),
                toLocalDateTime(record.startedAt()), endedTimestamp(record));
        }
        saveSteps(record);
    }

    /**
     * Writes each of an execution's step rows.
     *
     * @param record the record being written, never {@code null}.
     */
    private void saveSteps(final SagaRecord record) {

        final List<SagaStepRecord> steps = record.steps();

        for (int position = 0; position < steps.size(); position++) {

            final SagaStepRecord step = steps.get(position);
            final int updated
                = jdbcTemplate.update(UPDATE_STEP, step.status().name(), step.failure(), record.sagaId(), position);

            if (updated == 0) {

                jdbcTemplate.update(INSERT_STEP, record.sagaId(), position, step.name(), step.kind().name(),
                    step.status().name(), step.failure());
            }
        }
    }

    @Override
    public Optional<SagaRecord> findById(final String sagaId) {

        Objects.requireNonNull(sagaId, "sagaId");
        return jdbcTemplate.query(SELECT_SAGA, sagaRowMapper(), sagaId).stream().findFirst();
    }

    @Override
    public List<SagaRecord> findRunning() {

        return jdbcTemplate.query(SELECT_RUNNING, sagaRowMapper());
    }

    @Override
    public List<SagaRecord> findRecent(final int limit) {

        return jdbcTemplate.query(SELECT_RECENT, sagaRowMapper(), Math.max(0, limit));
    }

    /**
     * Returns the mapper rebuilding an execution from its stored row.
     *
     * <p>
     * Columns are read by name rather than by position so the mapper
     * stays correct if the select list is ever reordered.
     * </p>
     *
     * @return the row mapper, never {@code null}.
     */
    private RowMapper<SagaRecord> sagaRowMapper() {

        return (rs, rowNum) -> {

            final String sagaId = rs.getString("saga_id");
            final Instant startedAt
                = Objects.requireNonNull(toInstant(rs.getObject("started_at", LocalDateTime.class)));

            return new SagaRecord(sagaId, rs.getString("saga_name"), SagaStatus.valueOf(rs.getString(STATUS_COLUMN)),
                readSteps(sagaId), startedAt, endedInstant(rs));
        };
    }

    /**
     * Returns the end timestamp to store, or {@code null} while running.
     *
     * @param  record the record being written, never {@code null}.
     * @return        the timestamp, or {@code null}.
     */
    private static @Nullable LocalDateTime endedTimestamp(final SagaRecord record) {

        return record.endedAtIfAny().map(JdbcSagaLog::toLocalDateTime).orElse(null);
    }

    /**
     * Converts an instant to the zone-free value the log columns store.
     *
     * @param  value the moment to store, never {@code null}.
     * @return       the value to write, never {@code null}.
     */
    private static LocalDateTime toLocalDateTime(final Instant value) {

        return LocalDateTime.ofInstant(value, ZoneOffset.UTC);
    }

    /**
     * Returns the row's stored end moment, or {@code null} while the
     * execution is still running.
     *
     * @param  row          the row being mapped, never {@code null}.
     * @return              the moment, or {@code null}.
     * @throws SQLException when the column cannot be read.
     */
    private static @Nullable Instant endedInstant(final ResultSet row) throws SQLException {

        return toInstant(row.getObject("ended_at", LocalDateTime.class));
    }

    /**
     * Converts a read local date-time to an instant, preserving
     * {@code null}.
     *
     * <p>
     * The saga-log columns are stored without a zone, so a read value is
     * interpreted as UTC — the same zone {@link
     * dev.daymor.ultimanexus.jvm.application.contract.saga.DefaultSagaCoordinator}
     * stamps its records in.
     * </p>
     *
     * @param  value the read value, or {@code null}.
     * @return       the instant, or {@code null}.
     */
    private static @Nullable Instant toInstant(final @Nullable LocalDateTime value) {

        if (value == null) {

            return null;
        }
        return value.toInstant(ZoneOffset.UTC);
    }

    /**
     * Reads one execution's step records, in declaration order.
     *
     * @param  sagaId the execution id, never {@code null}.
     * @return        the step records, never {@code null}.
     */
    private List<SagaStepRecord> readSteps(final String sagaId) {

        return new ArrayList<>(jdbcTemplate.query(SELECT_STEPS,
            (rs, rowNum) -> new SagaStepRecord(rs.getString("step_name"),
                SagaStepKind.valueOf(rs.getString("step_kind")), StepStatus.valueOf(rs.getString(STATUS_COLUMN)),
                rs.getString("failure")),
            sagaId));
    }
}
