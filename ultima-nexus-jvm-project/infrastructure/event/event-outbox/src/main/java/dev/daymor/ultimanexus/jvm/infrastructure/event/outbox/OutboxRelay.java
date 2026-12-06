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

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Objects;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import dev.daymor.ultimanexus.jvm.application.contract.event.EventMessage;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventMessagePublisher;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventType;

/**
 * Scheduled relay that forwards persisted outbox rows to the broker and
 * marks them processed, giving at-least-once delivery.
 *
 * <p>
 * On each {@link #drain()} the relay claims a batch of unprocessed rows
 * with {@code FOR UPDATE SKIP LOCKED} — so concurrent instances never
 * grab the same row — forwards each to the delegate
 * {@link EventMessagePublisher}, and stamps {@code processed_at}. The
 * whole batch runs in one transaction: a row is marked processed only
 * after its send returns, and a send failure rolls the batch back so
 * the rows are retried on the next run (the {@code attempts} column is
 * bumped for visibility). Because delivery happens before the commit
 * that marks the row done, a crash between send and commit re-delivers
 * — at-least-once, never at-most-once.
 * </p>
 *
 * {@snippet :
 * OutboxRelay relay = new OutboxRelay(jdbcTemplate, transactionManager, brokerPublisher, 100);
 * relay.drain(); // normally invoked by @Scheduled
 * }
 *
 * @author Malcolm Rozé
 * @see    EventOutboxPublisher
 * @see    EventMessagePublisher
 * @since  0.9.0
 */
public final class OutboxRelay {

    /** Selects and locks a batch of unprocessed rows, oldest first. */
    private static final String CLAIM_SQL = "SELECT id, event_type, entity_type, entity_id, payload, occurred_at "
        + "FROM un_event_outbox WHERE processed_at IS NULL "
        + "ORDER BY occurred_at FOR UPDATE SKIP LOCKED LIMIT ?";

    /** Marks a forwarded row processed and records the delivery instant. */
    private static final String MARK_PROCESSED_SQL
        = "UPDATE un_event_outbox " + "SET processed_at = ?, attempts = attempts + 1 WHERE id = ?";

    /** Logger for relay diagnostics. */
    private static final Logger LOG = LoggerFactory.getLogger(OutboxRelay.class);

    /** The JDBC operations template used to claim and mark rows. */
    private final JdbcTemplate jdbcTemplate;

    /** The broker the claimed messages are forwarded to. */
    private final EventMessagePublisher delegate;

    /** Maximum rows claimed and forwarded per drain. */
    private final int batchSize;

    /** Wraps each drain in a single transaction without proxying. */
    private final TransactionTemplate transactionTemplate;

    /**
     * Creates a relay forwarding to the given broker.
     *
     * @param jdbcTemplate       the configured JDBC operations template,
     *                           never {@code null}.
     * @param transactionManager the transaction manager the drain runs
     *                           under, never {@code null}.
     * @param delegate           the broker the messages are forwarded
     *                           to, never {@code null}.
     * @param batchSize          the maximum rows forwarded per drain,
     *                           must be strictly positive.
     */
    public OutboxRelay(
        final JdbcTemplate jdbcTemplate, final PlatformTransactionManager transactionManager,
        final EventMessagePublisher delegate, final int batchSize) {

        this.jdbcTemplate = Objects.requireNonNull(jdbcTemplate, "jdbcTemplate");
        this.delegate = Objects.requireNonNull(delegate, "delegate");
        Objects.requireNonNull(transactionManager, "transactionManager");
        this.transactionTemplate = new TransactionTemplate(transactionManager);

        if (batchSize <= 0) {

            throw new IllegalArgumentException("batchSize must be strictly positive");
        }
        this.batchSize = batchSize;
    }

    /**
     * Claims, forwards, and marks processed one batch of outbox rows,
     * all in a single transaction.
     *
     * @return the number of rows forwarded in this drain.
     */
    public int drain() {

        final Integer forwarded = transactionTemplate.execute(status -> drainBatch());

        if (forwarded == null) {

            return 0;
        }
        return forwarded;
    }

    private int drainBatch() {

        final List<OutboxRow> rows = jdbcTemplate.query(CLAIM_SQL, (rs, rowNum) -> mapRow(rs), batchSize);

        for (final OutboxRow row: rows) {

            delegate.send(row.toMessage());
            jdbcTemplate.update(MARK_PROCESSED_SQL, OffsetDateTime.now(), row.id());
        }

        if (!rows.isEmpty() && LOG.isDebugEnabled()) {

            LOG.debug("Outbox relay forwarded {} event(s)", rows.size());
        }
        return rows.size();
    }

    private static OutboxRow mapRow(final ResultSet rs) throws SQLException {

        return new OutboxRow(rs.getString("id"), EventType.valueOf(rs.getString("event_type")),
            rs.getString("entity_type"), rs.getString("entity_id"), rs.getString("payload"),
            rs.getObject("occurred_at", OffsetDateTime.class));
    }

    /**
     * A single claimed outbox row, mapped from the result set.
     *
     * @param id         the row identifier.
     * @param eventType  the lifecycle change.
     * @param entityType the entity's canonical name.
     * @param entityId   the stringified entity id.
     * @param payload    the serialized entity.
     * @param occurredAt the publish instant.
     */
    private record OutboxRow(
        String id, EventType eventType, String entityType, String entityId, String payload, OffsetDateTime occurredAt) {

        private EventMessage toMessage() {

            return new EventMessage(eventType, entityType, entityId, payload, occurredAt.toInstant());
        }
    }
}
