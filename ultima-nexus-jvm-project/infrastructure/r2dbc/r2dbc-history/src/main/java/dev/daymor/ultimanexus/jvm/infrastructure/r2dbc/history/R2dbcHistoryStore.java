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

package dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.history;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.Flow;

import io.r2dbc.spi.Readable;
import org.jspecify.annotations.Nullable;
import org.springframework.r2dbc.core.DatabaseClient;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.event.EventType;
import dev.daymor.ultimanexus.jvm.application.contract.history.AuditedRef;
import dev.daymor.ultimanexus.jvm.application.contract.history.HistoryQuery;
import dev.daymor.ultimanexus.jvm.application.contract.history.HistoryRecord;
import dev.daymor.ultimanexus.jvm.application.contract.history.HistoryStateCodec;
import dev.daymor.ultimanexus.jvm.application.contract.history.ReactiveHistoryPort;
import dev.daymor.ultimanexus.jvm.application.contract.history.ReactiveHistoryWriterPort;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.OffsetPage;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.OffsetPageRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Page;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.PageRequest;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * The reactive relational audit-trail store, fulfilling the reactive read
 * port over a {@link DatabaseClient}.
 *
 * <p>
 * The reactive peer of the blocking {@code JdbcHistoryStore}. It reads the
 * same framework-owned {@code entity_history} table, so a JPA, jOOQ, or
 * R2DBC application all record and read through one shared trail — and it
 * uses the {@link DatabaseClient} directly rather than a mapped entity, so
 * the trail never registers a repository that would replace the
 * application's own R2DBC repository scanning.
 * </p>
 *
 * <p>
 * A trail is read newest-revision-first by offset page. Cursor pagination
 * is deliberately not offered here: a trail is read by page from its most
 * recent end, the row count per entity is bounded in practice, and
 * offset-only sidesteps the keyset-ordering hazards a mixed-type cursor
 * carries.
 * </p>
 *
 * {@snippet :
 *
 * R2dbcHistoryStore store = new R2dbcHistoryStore(databaseClient, codec);
 *
 * Flow.Publisher<Page<HistoryRecord>> trail
 *     = store.findRevisions(HistoryQuery.of(AuditedRef.of("Order", orderId.toString())), PageRequest.ofPage(1));
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveHistoryPort
 * @since  0.9.0
 */
public class R2dbcHistoryStore implements ReactiveHistoryPort, ReactiveHistoryWriterPort {

    /** The columns every read projects, in the order the row mapper expects. */
    private static final String COLUMNS
        = "entity_type, entity_id, revision, kind, changed_by, changed_at, tenant, state_json";

    /** The projection prefix shared by every read. */
    private static final String SELECT = "SELECT ";

    /**
     * The trail scope shared by every read: one entity, within its tenant. A read naming no tenant finds only a trail
     * recorded without one, never another tenant's.
     */
    private static final String SCOPE = " FROM entity_history WHERE entity_type = :entityType"
        + " AND entity_id = :entityId AND (tenant = :tenant OR (tenant IS NULL AND :tenant IS NULL))";

    /** Reads one page of an entity's trail, newest revision first. */
    private static final String SELECT_TRAIL_SQL
        = SELECT + COLUMNS + SCOPE + " ORDER BY revision DESC LIMIT :size OFFSET :offset";

    /** Counts an entity's recorded revisions, for the page total. */
    private static final String COUNT_TRAIL_SQL = SELECT + "COUNT(*)" + SCOPE;

    /** Reads one recorded revision of an entity. */
    private static final String SELECT_REVISION_SQL = SELECT + COLUMNS + SCOPE + " AND revision = :revision";

    /** The bind and column name of the revision number. */
    private static final String REVISION = "revision";

    /** The bind and column name of the change kind. */
    private static final String KIND = "kind";

    /** The bind name of the changing principal. */
    private static final String CHANGED_BY = "changedBy";

    /** The column name of the changing principal. */
    private static final String CHANGED_BY_COLUMN = "changed_by";

    /** The bind name of the commit instant. */
    private static final String CHANGED_AT = "changedAt";

    /** The column name of the commit instant. */
    private static final String CHANGED_AT_COLUMN = "changed_at";

    /** The bind name of the serialised state, shared by both append statements. */
    private static final String STATE_JSON = "stateJson";

    /** The opening of both append statements. */
    private static final String INSERT_PREFIX = "INSERT INTO entity_history (id, ";

    /** Appends one recorded revision at a caller-chosen number. */
    private static final String INSERT_SQL = INSERT_PREFIX
        + COLUMNS
        + ") VALUES (:id, :entityType, :entityId, :revision, :kind, :changedBy, :changedAt, :tenant, :stateJson)";

    /**
     * Appends one recorded revision, allocating its number inside the same
     * statement.
     *
     * <p>
     * {@code SELECT MAX(revision) + 1} in a separate round trip is a read-then-write
     * race: two writes for the same entity both read the same maximum and then
     * collide on {@code uk_entity_history_revision}, which surfaces to the caller
     * as a spurious {@code 409} on a transition that was perfectly valid. Reading
     * the maximum in the {@code INSERT}'s own subquery makes the allocation and
     * the append one atomic statement.
     * </p>
     */
    private static final String INSERT_NEXT_SQL = INSERT_PREFIX
        + COLUMNS
        + ") SELECT :id, :entityType, :entityId,"
        + " COALESCE((SELECT MAX(h.revision) FROM entity_history h"
        + " WHERE h.entity_type = :entityType AND h.entity_id = :entityId), 0) + 1,"
        + " :kind, :changedBy, :changedAt, :tenant, :stateJson";

    /** The bind name of the audited entity type. */
    private static final String ENTITY_TYPE = "entityType";

    /** The bind name of the audited entity id. */
    private static final String ENTITY_ID = "entityId";

    /** The bind name of the owning tenant. */
    private static final String TENANT = "tenant";

    /** The argument name reported when a null query is passed. */
    private static final String QUERY_ARG = "query";

    /** The reactive client the trail is read through. */
    private final DatabaseClient databaseClient;

    /** The pluggable codec the recorded state is decoded through. */
    private final HistoryStateCodec codec;

    /**
     * Creates a store over the given client and codec.
     *
     * @param databaseClient the reactive database client, never
     *                       {@code null}.
     * @param codec          the recorded-state codec, never {@code null}.
     */
    public R2dbcHistoryStore(final DatabaseClient databaseClient, final HistoryStateCodec codec) {

        this.databaseClient = Objects.requireNonNull(databaseClient, "databaseClient");
        this.codec = Objects.requireNonNull(codec, "codec");
    }

    @Override
    public Flow.Publisher<Page<HistoryRecord>> findRevisions(final HistoryQuery query, final PageRequest request) {

        Objects.requireNonNull(query, QUERY_ARG);
        Objects.requireNonNull(request, "request");

        if (!(request instanceof final OffsetPageRequest offset)) {

            return ReactorFlow.toFlow(Mono
                .error(new IllegalArgumentException("An audit trail is read by offset page, got " + request.mode())));
        }
        final Mono<Page<HistoryRecord>> page = scoped(SELECT_TRAIL_SQL, query).bind("size", offset.size())
            .bind("offset", offset.zeroIndexedPage() * offset.size())
            .map(this::toRecord)
            .all()
            .collectList()
            .flatMap(content -> assemblePage(content, request, query));
        return ReactorFlow.toFlow(page);
    }

    @Override
    public Flow.Publisher<HistoryRecord> findRevision(final HistoryQuery query) {

        Objects.requireNonNull(query, QUERY_ARG);
        final Long revision = query.revision();

        if (revision == null) {

            return ReactorFlow.toFlow(Mono.empty());
        }
        final Mono<HistoryRecord> record
            = scoped(SELECT_REVISION_SQL, query).bind(REVISION, revision).map(this::toRecord).one();
        return ReactorFlow.toFlow(record);
    }

    @Override
    public Flow.Publisher<Void> append(final HistoryRecord record) {

        Objects.requireNonNull(record, "record");
        return ReactorFlow.toFlow(appendRecord(record).then(Mono.empty()));
    }

    private Mono<Void> appendRecord(final HistoryRecord record) {

        if (record.revision() > 0) {

            return insert(record, record.revision());
        }

        return insertNext(record);
    }

    private Mono<Void> insertNext(final HistoryRecord record) {

        DatabaseClient.GenericExecuteSpec spec = databaseClient.sql(INSERT_NEXT_SQL)
            .bind("id", UUID.randomUUID())
            .bind(ENTITY_TYPE, record.entityType())
            .bind(ENTITY_ID, record.entityId())
            .bind(KIND, record.kind().name())
            .bind(CHANGED_AT, LocalDateTime.ofInstant(record.changedAt(), ZoneOffset.UTC))
            .bind(STATE_JSON, codec.encode(record.state()));
        spec = bindNullable(spec, CHANGED_BY, record.changedBy());
        spec = bindNullable(spec, TENANT, record.tenant());

        return spec.then();
    }

    private Mono<Void> insert(final HistoryRecord record, final long revision) {

        DatabaseClient.GenericExecuteSpec spec = databaseClient.sql(INSERT_SQL)
            .bind("id", UUID.randomUUID())
            .bind(ENTITY_TYPE, record.entityType())
            .bind(ENTITY_ID, record.entityId())
            .bind(REVISION, revision)
            .bind(KIND, record.kind().name())
            .bind(CHANGED_AT, LocalDateTime.ofInstant(record.changedAt(), ZoneOffset.UTC))
            .bind(STATE_JSON, codec.encode(record.state()));
        spec = bindNullable(spec, CHANGED_BY, record.changedBy());
        spec = bindNullable(spec, TENANT, record.tenant());
        return spec.then();
    }

    private static DatabaseClient.GenericExecuteSpec bindNullable(
        final DatabaseClient.GenericExecuteSpec spec, final String name, final @Nullable String value) {

        if (value == null) {

            return spec.bindNull(name, String.class);
        }
        return spec.bind(name, value);
    }

    private Mono<Page<HistoryRecord>> assemblePage(
        final java.util.List<HistoryRecord> content, final PageRequest request, final HistoryQuery query) {

        if (!request.requestTotal()) {

            return Mono.just(OffsetPage.of(content, request));
        }
        return countOf(query).map(total -> OffsetPage.of(content, request, total));
    }

    private Mono<Long> countOf(final HistoryQuery query) {

        return scoped(COUNT_TRAIL_SQL, query).map((row, metadata) -> row.get(0, Long.class)).one().defaultIfEmpty(0L);
    }

    private DatabaseClient.GenericExecuteSpec scoped(final String sql, final HistoryQuery query) {

        final DatabaseClient.GenericExecuteSpec spec
            = databaseClient.sql(sql).bind(ENTITY_TYPE, query.entityType()).bind(ENTITY_ID, query.entityId());
        final String tenant = query.tenant();

        if (tenant == null) {

            return spec.bindNull(TENANT, String.class);
        }
        return spec.bind(TENANT, tenant);
    }

    private HistoryRecord toRecord(final Readable row) {

        @Nullable
        final String changedBy = row.get(CHANGED_BY_COLUMN, String.class);
        @Nullable
        final String tenant = row.get(TENANT, String.class);
        final AuditedRef ref = new AuditedRef(text(row, "entity_type"), text(row, "entity_id"), tenant);
        return new HistoryRecord(ref, longValue(row, REVISION), EventType.valueOf(text(row, KIND)), changedBy,
            changedAt(row), codec.decode(text(row, "state_json")));
    }

    private static String text(final Readable row, final String column) {

        return Objects.requireNonNull(row.get(column, String.class), column);
    }

    private static long longValue(final Readable row, final String column) {

        return Objects.requireNonNull(row.get(column, Long.class), column);
    }

    // The trail's changed_at is a timestamp-without-time-zone recorded in UTC (the blocking store writes it from an
    // Instant), so it reads back as a LocalDateTime and is re-anchored to UTC rather than the JVM's default zone.
    private static Instant changedAt(final Readable row) {

        final LocalDateTime committed
            = Objects.requireNonNull(row.get(CHANGED_AT_COLUMN, LocalDateTime.class), CHANGED_AT_COLUMN);
        return committed.toInstant(ZoneOffset.UTC);
    }
}
