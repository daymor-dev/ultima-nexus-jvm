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

package dev.daymor.ultimanexus.jvm.infrastructure.r2dbc;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.r2dbc.test.autoconfigure.DataR2dbcTest;
import org.springframework.data.annotation.Id;
import org.springframework.data.r2dbc.core.R2dbcEntityTemplate;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.InsertOnlyProperty;
import org.springframework.data.relational.core.mapping.Table;
import org.springframework.data.relational.core.query.Criteria;
import org.springframework.data.relational.core.query.Query;
import reactor.test.StepVerifier;

import dev.daymor.ultimanexus.jvm.application.contract.filter.AggregateProjection;
import dev.daymor.ultimanexus.jvm.application.contract.filter.AggregateRequest;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.OffsetPageRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Order;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration test proving {@link R2dbcSoftDelete} hides, lists and restores
 * rows in the database, against a live Postgres.
 *
 * <p>
 * Spring Data R2DBC has no soft-delete support of its own, so the
 * {@code deleted} flag is a mapped column the framework writes: the cases here
 * decide that a soft delete is one {@code UPDATE} that only matches a visible
 * row, that a restore only matches a hidden one, that the executor's standing
 * criteria hides the trash from every read, and that an entity write cannot
 * bring a deleted row back — the reason the flag is an insert-only property.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@DataR2dbcTest
class R2dbcSoftDeleteIT {

    /** The page size of the queries. */
    private static final int PAGE_SIZE = 10;

    /** The label the seeded row starts with. */
    private static final String FIRST = "first";

    /** The response key of the field-less row count. */
    private static final String COUNT_KEY = "count";

    /** The label a stale replacement carries. */
    private static final String EDITED = "edited";

    /** The label of the second seeded row. */
    private static final String SECOND = "second";

    /** The autowired reactive template the helper runs against. */
    @Autowired
    private R2dbcEntityTemplate template;

    /** The helper under test. */
    private R2dbcSoftDelete<ArchiveRow> softDelete;

    /** The executor reading only visible rows. */
    private R2dbcQueryExecutor<ArchiveRow> executor;

    @BeforeEach
    void setUp() {

        template.getDatabaseClient()
            .sql("CREATE TABLE IF NOT EXISTS soft_archive (id UUID PRIMARY KEY, label VARCHAR(64), "
                + "deleted BOOLEAN NOT NULL)")
            .then()
            .then(template.getDatabaseClient().sql("DELETE FROM soft_archive").then())
            .block();
        softDelete = new R2dbcSoftDelete<>(template, ArchiveRow.class);
        executor = new R2dbcQueryExecutor<>(template, ArchiveRow.class, R2dbcSoftDelete.visible());
    }

    @Test
    void shouldHideRowFromReadsWhenMarkedDeleted() {

        final ArchiveRow row = seed(FIRST);
        seed(SECOND);

        StepVerifier.create(softDelete.markDeleted(byId(row))).expectNext(1L).verifyComplete();

        StepVerifier.create(executor.count()).expectNext(1L).verifyComplete();
        StepVerifier.create(executor.findAll(page()).map(ArchiveRow::label)).expectNext(SECOND).verifyComplete();
        StepVerifier.create(executor.countMatching(byId(row))).expectNext(0L).verifyComplete();
        StepVerifier.create(executor.findAllMatching(byId(row), page())).verifyComplete();
    }

    @Test
    void shouldKeepRowStoredWhenMarkedDeleted() {

        final ArchiveRow row = seed(FIRST);

        softDelete.markDeleted(byId(row)).block();

        StepVerifier.create(template.count(Query.empty(), ArchiveRow.class)).expectNext(1L).verifyComplete();
    }

    @Test
    void shouldMatchNothingWhenMarkingAnAlreadyDeletedRow() {

        final ArchiveRow row = seed(FIRST);
        softDelete.markDeleted(byId(row)).block();

        StepVerifier.create(softDelete.markDeleted(byId(row))).expectNext(0L).verifyComplete();
    }

    @Test
    void shouldMatchNothingWhenMarkingAnUnknownRow() {

        StepVerifier.create(softDelete.markDeleted(Criteria.where("id").is(UUID.randomUUID())))
            .expectNext(0L)
            .verifyComplete();
    }

    @Test
    void shouldShowRowAgainWhenRestored() {

        final ArchiveRow row = seed(FIRST);
        softDelete.markDeleted(byId(row)).block();

        StepVerifier.create(softDelete.restore(byId(row))).expectNext(1L).verifyComplete();

        StepVerifier.create(executor.findAll(page()).map(ArchiveRow::label)).expectNext(FIRST).verifyComplete();
    }

    @Test
    void shouldMatchNothingWhenRestoringRowThatIsNotDeleted() {

        final ArchiveRow row = seed(FIRST);

        StepVerifier.create(softDelete.restore(byId(row))).expectNext(0L).verifyComplete();
    }

    @Test
    void shouldListOnlyDeletedRowsInIdOrder() {

        final ArchiveRow kept = seed("kept");
        final ArchiveRow first = seed(FIRST);
        final ArchiveRow second = seed(SECOND);
        softDelete.markDeleted(byId(second)).block();
        softDelete.markDeleted(byId(first)).block();

        // The database orders a uuid by its bytes; the canonical lowercase text sorts the same way, unlike
        // UUID.compareTo.
        final List<UUID> expected
            = Stream.of(first, second).map(ArchiveRow::id).sorted(Comparator.comparing(UUID::toString)).toList();

        StepVerifier.create(softDelete.findDeleted(Criteria.empty()).map(ArchiveRow::id).collectList())
            .assertNext(ids -> assertThat(ids).containsExactlyElementsOf(expected).doesNotContain(kept.id()))
            .verifyComplete();
    }

    @Test
    void shouldKeepRowDeletedWhenAnEntityWriteReplacesIt() {

        final ArchiveRow row = seed(FIRST);
        softDelete.markDeleted(byId(row)).block();

        // The replacement a stale writer holds carries deleted = false; an insert-only flag must not write it back.
        StepVerifier.create(template.update(new ArchiveRow(row.id(), EDITED, false)))
            .expectNextCount(1L)
            .verifyComplete();

        StepVerifier.create(executor.count()).expectNext(0L).verifyComplete();
        StepVerifier.create(softDelete.findDeleted(byId(row)).map(ArchiveRow::label))
            .expectNext(EDITED)
            .verifyComplete();
    }

    @Test
    void shouldWriteNothingWhenTheConditionalWriterTargetsDeletedRow() {

        final ArchiveRow row = seed(FIRST);
        softDelete.markDeleted(byId(row)).block();
        final R2dbcConditionalWriter<ArchiveRow> writer
            = new R2dbcConditionalWriter<>(template, ArchiveRow.class, R2dbcSoftDelete.visible());

        StepVerifier.create(writer.updateIf(new ArchiveRow(row.id(), EDITED, false), Criteria.empty()))
            .verifyComplete();
        StepVerifier.create(writer.updateWithin(new ArchiveRow(row.id(), EDITED, false), Criteria.empty()))
            .verifyComplete();

        StepVerifier.create(softDelete.findDeleted(byId(row)).map(ArchiveRow::label))
            .expectNext(FIRST)
            .verifyComplete();
    }

    @Test
    void shouldWriteWhenTheConditionalWriterTargetsVisibleRow() {

        final ArchiveRow row = seed(FIRST);
        final R2dbcConditionalWriter<ArchiveRow> writer
            = new R2dbcConditionalWriter<>(template, ArchiveRow.class, R2dbcSoftDelete.visible());

        StepVerifier.create(writer.updateIf(new ArchiveRow(row.id(), EDITED, false), Criteria.empty()))
            .expectNextCount(1L)
            .verifyComplete();

        StepVerifier.create(executor.findAll(page()).map(ArchiveRow::label)).expectNext(EDITED).verifyComplete();
    }

    @Test
    void shouldAggregateOnlyVisibleRowsWhenStandingCriteriaIsGiven() {

        final ArchiveRow row = seed(FIRST);
        seed(SECOND);
        softDelete.markDeleted(byId(row)).block();
        final R2dbcAggregateExecutor<ArchiveRow> aggregates
            = new R2dbcAggregateExecutor<>(template, ArchiveRow.class, R2dbcSoftDelete.visible());
        final AggregateRequest count = AggregateRequest.of(List.of(AggregateProjection.parse("count()")), List.of());

        StepVerifier.create(aggregates.aggregate(count, FilterRequest.empty()))
            .assertNext(total -> assertThat(total).containsEntry(COUNT_KEY, 1L))
            .verifyComplete();
        StepVerifier.create(aggregates.aggregateMatching(count, Criteria.empty()))
            .assertNext(total -> assertThat(total).containsEntry(COUNT_KEY, 1L))
            .verifyComplete();
    }

    private ArchiveRow seed(final String label) {

        return template.insert(new ArchiveRow(UUID.randomUUID(), label, false)).block();
    }

    private static Criteria byId(final ArchiveRow row) {

        return Criteria.where("id").is(row.id());
    }

    private static FindAllQuery<ArchiveRow> page() {

        return FindAllQuery.of(new OffsetPageRequest(1, PAGE_SIZE, false), Order.unsorted());
    }

    /**
     * A row of the table the helper soft-deletes from.
     *
     * @param id      the identifier.
     * @param label   a label.
     * @param deleted the soft-delete flag, written on insert only.
     */
    @Table("soft_archive")
    private record ArchiveRow(
        @Id UUID id, @Column("label") String label, @InsertOnlyProperty @Column("deleted") boolean deleted) {}
}
