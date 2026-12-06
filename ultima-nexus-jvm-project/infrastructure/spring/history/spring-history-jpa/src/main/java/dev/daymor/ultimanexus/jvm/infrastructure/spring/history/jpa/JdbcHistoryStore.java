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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.history.jpa;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import dev.daymor.ultimanexus.jvm.application.contract.event.EventType;
import dev.daymor.ultimanexus.jvm.application.contract.history.AuditedRef;
import dev.daymor.ultimanexus.jvm.application.contract.history.HistoryPort;
import dev.daymor.ultimanexus.jvm.application.contract.history.HistoryQuery;
import dev.daymor.ultimanexus.jvm.application.contract.history.HistoryRecord;
import dev.daymor.ultimanexus.jvm.application.contract.history.HistoryStateCodec;
import dev.daymor.ultimanexus.jvm.application.contract.history.HistoryWriterPort;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.OffsetPage;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.OffsetPageRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Page;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.PageRequest;

/**
 * The relational audit-trail store, fulfilling both history ports.
 *
 * <p>
 * The first backend behind the neutral contract. It is deliberately
 * built on plain JDBC rather than a mapped entity: the trail table is
 * framework-owned, and registering a framework entity and repository
 * through {@code @EnableJpaRepositories} would replace Spring Boot's
 * default repository scanning and silently stop an application's own
 * repositories from being discovered. Plain JDBC keeps the store
 * invisible to the application's persistence configuration, and lets the
 * same store serve a JPA, jOOQ, or R2DBC application that shares the
 * datasource.
 * </p>
 *
 * <p>
 * Appending runs in its own transaction. The bridge calls it after the
 * originating write has already committed, so there is no transaction
 * left to join; a new one makes the append durable in its own right.
 * </p>
 *
 * {@snippet :
 *
 * JdbcHistoryStore store = new JdbcHistoryStore(jdbcTemplate, codec);
 *
 * Page<HistoryRecord> trail
 *     = store.findRevisions(HistoryQuery.of(AuditedRef.of("Order", orderId.toString())), PageRequest.ofPage(1));
 * }
 *
 * @author Malcolm Rozé
 * @see    HistoryPort
 * @see    HistoryWriterPort
 * @since  0.9.0
 */
public class JdbcHistoryStore implements HistoryPort, HistoryWriterPort {

    /** The columns every read projects, in the order the row mapper expects. */
    private static final String COLUMNS
        = "entity_type, entity_id, revision, kind, changed_by, changed_at, tenant, state_json";

    /** The projection prefix shared by every read. */
    private static final String SELECT = "SELECT ";

    /**
     * The trail scope shared by every read: one entity, within its tenant. A read naming no tenant finds only a trail
     * recorded without one, never another tenant's.
     */
    private static final String SCOPE = " FROM entity_history WHERE entity_type = ? AND entity_id = ?"
        + " AND (tenant = ? OR (tenant IS NULL AND CAST(? AS VARCHAR) IS NULL))";

    /** Reads one page of an entity's trail, newest revision first. */
    private static final String SELECT_TRAIL_SQL
        = SELECT + COLUMNS + SCOPE + " ORDER BY revision DESC LIMIT ? OFFSET ?";

    /** Counts an entity's recorded revisions, for the page total. */
    private static final String COUNT_TRAIL_SQL = SELECT + "COUNT(*)" + SCOPE;

    /** Reads one recorded revision of an entity. */
    private static final String SELECT_REVISION_SQL = SELECT + COLUMNS + SCOPE + " AND revision = ?";

    /** Returns the entity's current highest revision, used to allocate the next. */
    private static final String MAX_REVISION_SQL
        = SELECT + "COALESCE(MAX(revision), 0) FROM entity_history WHERE entity_type = ? AND entity_id = ?";

    /** Appends one recorded revision. */
    private static final String INSERT_SQL
        = "INSERT INTO entity_history (id, " + COLUMNS + ") VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";

    /** The argument name reported when a null query is passed. */
    private static final String QUERY_ARG = "query";

    /** The JDBC operations template the trail is read and written through. */
    private final JdbcTemplate jdbcTemplate;

    /** The pluggable codec the recorded state is stored through. */
    private final HistoryStateCodec codec;

    /** Maps one stored row to the neutral record. */
    private final RowMapper<HistoryRecord> rowMapper;

    /**
     * Creates a store over the given template and codec.
     *
     * @param jdbcTemplate the JDBC operations template, never
     *                     {@code null}.
     * @param codec        the recorded-state codec, never {@code null}.
     */
    public JdbcHistoryStore(final JdbcTemplate jdbcTemplate, final HistoryStateCodec codec) {

        this.jdbcTemplate = Objects.requireNonNull(jdbcTemplate, "jdbcTemplate");
        this.codec = Objects.requireNonNull(codec, "codec");
        this.rowMapper = this::toRecord;
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void append(final HistoryRecord record) {

        Objects.requireNonNull(record, "record");
        jdbcTemplate.update(INSERT_SQL, UUID.randomUUID(), record.entityType(), record.entityId(), revisionFor(record),
            record.kind().name(), record.changedBy(), Timestamp.from(record.changedAt()), record.tenant(),
            codec.encode(record.state()));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<HistoryRecord> findRevisions(final HistoryQuery query, final PageRequest request) {

        Objects.requireNonNull(query, QUERY_ARG);
        Objects.requireNonNull(request, "request");

        if (!(request instanceof final OffsetPageRequest offset)) {

            throw new IllegalArgumentException("An audit trail is read by offset page, got " + request.mode());
        }
        final List<HistoryRecord> content = jdbcTemplate.query(SELECT_TRAIL_SQL, rowMapper, query.entityType(),
            query.entityId(), query.tenant(), query.tenant(), offset.size(), offset.zeroIndexedPage() * offset.size());

        if (!request.requestTotal()) {

            return OffsetPage.of(content, request);
        }
        return OffsetPage.of(content, request, countOf(query));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<HistoryRecord> findRevision(final HistoryQuery query) {

        Objects.requireNonNull(query, QUERY_ARG);
        final Long revision = query.revision();

        if (revision == null) {

            return Optional.empty();
        }
        return jdbcTemplate
            .query(SELECT_REVISION_SQL, rowMapper, query.entityType(), query.entityId(), query.tenant(), query.tenant(),
                revision)
            .stream()
            .findFirst();
    }

    private long countOf(final HistoryQuery query) {

        final Long total = jdbcTemplate.queryForObject(COUNT_TRAIL_SQL, Long.class, query.entityType(),
            query.entityId(), query.tenant(), query.tenant());

        if (total == null) {

            return 0L;
        }
        return total;
    }

    /**
     * Returns the revision number the record is stored under.
     *
     * <p>
     * A caller that already allocated a revision keeps it; otherwise the
     * next one is derived from the trail's current high-water mark. The
     * unique constraint on {@code (entity_type, entity_id, revision)}
     * makes a concurrent double-allocation fail loudly rather than
     * silently overwrite a recorded revision.
     * </p>
     *
     * @param  record the revision being appended.
     * @return        the revision number to store.
     */
    private long revisionFor(final HistoryRecord record) {

        if (record.revision() > 0) {

            return record.revision();
        }
        final Long highest
            = jdbcTemplate.queryForObject(MAX_REVISION_SQL, Long.class, record.entityType(), record.entityId());

        if (highest == null) {

            return 1L;
        }
        return highest + 1;
    }

    // rowNumber is unused: RowMapper's contract passes it, but a revision is fully described by its own row.
    @SuppressWarnings("PMD.UnusedFormalParameter")
    private HistoryRecord toRecord(final ResultSet row, final int rowNumber) throws SQLException {

        @Nullable
        final String changedBy = row.getString("changed_by");
        @Nullable
        final String tenant = row.getString("tenant");
        final Instant changedAt = row.getTimestamp("changed_at").toInstant();
        final AuditedRef ref = new AuditedRef(row.getString("entity_type"), row.getString("entity_id"), tenant);
        return new HistoryRecord(ref, row.getLong("revision"), EventType.valueOf(row.getString("kind")), changedBy,
            changedAt, codec.decode(row.getString("state_json")));
    }
}
