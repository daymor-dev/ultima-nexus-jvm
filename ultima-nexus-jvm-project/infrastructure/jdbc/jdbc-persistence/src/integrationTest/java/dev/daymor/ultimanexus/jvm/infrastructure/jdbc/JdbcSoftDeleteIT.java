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

package dev.daymor.ultimanexus.jvm.infrastructure.jdbc;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.JdbcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.InsertOnlyProperty;
import org.springframework.data.relational.core.mapping.RelationalPersistentEntity;
import org.springframework.data.relational.core.mapping.Table;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import dev.daymor.ultimanexus.jvm.annotation.Operator;
import dev.daymor.ultimanexus.jvm.application.contract.filter.AggregateProjection;
import dev.daymor.ultimanexus.jvm.application.contract.filter.AggregateRequest;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterCriterion;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.OffsetPageRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Integration test of {@link JdbcSoftDelete} and the executors and writer confined to the visible rows, against a
 * live PostgreSQL.
 *
 * <p>
 * The cases decide what a soft delete promises on the blocking JDBC stack: a delete flags the row instead of removing
 * it, every read path leaves the trash out, a restore brings the row back, a transition that matches no row in the
 * expected state reports it, and a replacement written from a stale read neither reaches a hidden row nor shows it
 * again.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@JdbcTest
@Import(JdbcConditionalWriterIT.ContainerConfig.class)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class JdbcSoftDeleteIT {

    /** The title every seeded dossier starts with. */
    private static final String ORIGINAL = "original";

    /** The title a rewrite stores. */
    private static final String REWRITTEN = "rewritten";

    /** The title of the dossier a case deletes. */
    private static final String DELETED_TITLE = "deleted";

    /** The title of the dossier a case leaves live. */
    private static final String LIVE_TITLE = "live";

    /** The response key of the field-less count. */
    private static final String COUNT = "count";

    /** The mapped property holding the title. */
    private static final String TITLE = "title";

    /** The statement counting the rows of the table, hidden ones included. */
    private static final String COUNT_ALL = "SELECT COUNT(*) FROM soft_dossier";

    /** The offset page every list read asks for. */
    private static final FindAllQuery<DossierRow> FIRST_PAGE
        = FindAllQuery.of(new OffsetPageRequest(1L, 50, true), Order.unsorted());

    /** The autowired Spring Data JDBC entry point. */
    @Autowired
    private JdbcAggregateOperations template;

    /** The autowired named-parameter operations. */
    @Autowired
    private NamedParameterJdbcOperations jdbc;

    /** The helper under test. */
    private JdbcSoftDelete<DossierRow> softDelete;

    /** The executor confined to the visible rows. */
    private JdbcQueryExecutor<DossierRow> executor;

    @BeforeEach
    void setUp() {

        jdbc.getJdbcOperations()
            .execute("CREATE TABLE IF NOT EXISTS soft_dossier (id UUID PRIMARY KEY, title VARCHAR(64) NOT NULL, "
                + "deleted BOOLEAN NOT NULL DEFAULT FALSE)");
        jdbc.getJdbcOperations()
            .execute(
                "CREATE TABLE IF NOT EXISTS soft_versioned_dossier (id UUID PRIMARY KEY, title VARCHAR(64) NOT NULL, "
                    + "version BIGINT, deleted BOOLEAN NOT NULL DEFAULT FALSE)");
        jdbc.getJdbcOperations().execute("DELETE FROM soft_dossier");
        softDelete = new JdbcSoftDelete<>(template, jdbc, DossierRow.class);
        executor
            = new JdbcQueryExecutor<>(template, jdbc, this::mappedEntity, DossierRow.class, JdbcSoftDelete.visible());
    }

    @Test
    void shouldFlagTheRowInsteadOfRemovingItWhenMarkedDeleted() {

        final UUID id = seed(ORIGINAL);

        assertThat(softDelete.markDeleted(id)).isTrue();

        assertThat(jdbc.getJdbcOperations().queryForObject(COUNT_ALL, Long.class)).as("the row is kept").isEqualTo(1L);
        assertThat(softDelete.findVisible(id)).isEmpty();
        assertThat(softDelete.existsVisible(id)).isFalse();
        assertThat(softDelete.findDeleted(id)).isPresent();
    }

    @Test
    void shouldReportNothingMatchedWhenDeletingDeletedOrUnknownRow() {

        final UUID id = seed(ORIGINAL);
        softDelete.markDeleted(id);

        assertThat(softDelete.markDeleted(id)).as("already deleted").isFalse();
        assertThat(softDelete.markDeleted(UUID.randomUUID())).as("unknown").isFalse();
    }

    @Test
    void shouldShowTheRowAgainWhenRestored() {

        final UUID id = seed(ORIGINAL);
        softDelete.markDeleted(id);

        assertThat(softDelete.restore(id)).isTrue();

        assertThat(softDelete.findVisible(id)).map(DossierRow::title).contains(ORIGINAL);
        assertThat(softDelete.findDeleted()).isEmpty();
    }

    @Test
    void shouldReportNothingMatchedWhenRestoringRowThatIsNotDeleted() {

        final UUID id = seed(ORIGINAL);

        assertThat(softDelete.restore(id)).isFalse();
        assertThat(softDelete.restore(UUID.randomUUID())).isFalse();
    }

    @Test
    void shouldListTheTrashInIdentifierOrderWithoutTheLiveRows() {

        final UUID deleted = seed(DELETED_TITLE);
        final UUID live = seed(LIVE_TITLE);
        softDelete.markDeleted(deleted);

        assertThat(softDelete.findDeleted()).extracting(DossierRow::id).containsExactly(deleted).doesNotContain(live);
    }

    @Test
    void shouldLeaveTheTrashOutOfPagesAndCountsWhenConfined() {

        final UUID deleted = seed(DELETED_TITLE);
        seed(LIVE_TITLE);
        softDelete.markDeleted(deleted);

        assertThat(executor.findAll(FIRST_PAGE).content()).extracting(DossierRow::title).containsExactly(LIVE_TITLE);
        assertThat(executor.count()).isEqualTo(1L);
        assertThat(executor.count(titleIs(DELETED_TITLE))).as("a filter cannot reach into the trash").isZero();
        assertThat(executor.findAll(titleIs(DELETED_TITLE), FIRST_PAGE).content()).isEmpty();
    }

    @Test
    void shouldKeepDisjunctionInsideVisibilityRestriction() {

        final UUID deleted = seed(DELETED_TITLE);
        seed(LIVE_TITLE);
        softDelete.markDeleted(deleted);
        final FilterRequest either = FilterRequest.of(List.of(FilterCriterion.of(TITLE, Operator.EQ, DELETED_TITLE),
            FilterCriterion.of(TITLE, Operator.EQ, LIVE_TITLE)), true);

        assertThat(executor.findAll(either, FIRST_PAGE).content()).extracting(DossierRow::title)
            .containsExactly(LIVE_TITLE);
        assertThat(executor.count(either)).isEqualTo(1L);
    }

    @Test
    void shouldLeaveTheTrashOutOfAggregatesWhenConfined() {

        final UUID deleted = seed(DELETED_TITLE);
        seed(LIVE_TITLE);
        softDelete.markDeleted(deleted);
        final AggregateRequest total = AggregateRequest.of(List.of(AggregateProjection.parse("count()")), List.of());

        final List<Map<String, Object>> everything = aggregator(false).aggregate(total, FilterRequest.empty());
        final List<Map<String, Object>> visible = aggregator(true).aggregate(total, FilterRequest.empty());

        assertThat(everything).hasSize(1);
        assertThat(visible).as("the confined aggregate").hasSize(1);
        assertThat(visible.getFirst()).containsEntry(COUNT, 1L);
        assertThat(everything.getFirst()).containsEntry(COUNT, 2L);
    }

    @Test
    void shouldNotWriteHiddenRowWhenConfinedWriterIsHandedStaleReplacement() {

        final UUID id = seed(ORIGINAL);
        final DossierRow stale = Objects.requireNonNull(template.findById(id, DossierRow.class));
        softDelete.markDeleted(id);

        final Optional<DossierRow> written = JdbcConditionalWriter.confinedToVisible(template, jdbc, DossierRow.class)
            .updateIf(new DossierRow(id, REWRITTEN, stale.deleted()), FilterRequest.empty());

        assertThat(written).as("the write reaches no row").isEmpty();
        assertThat(softDelete.findDeleted(id)).map(DossierRow::title).contains(ORIGINAL);
    }

    @Test
    void shouldReplaceVisibleRowAndLeaveHiddenRowUntouchedWhenReplacing() {

        final UUID live = seed(ORIGINAL);
        final UUID hidden = seed(ORIGINAL);
        softDelete.markDeleted(hidden);
        final JdbcConditionalWriter<DossierRow> writer
            = JdbcConditionalWriter.confinedToVisible(template, jdbc, DossierRow.class);

        final Optional<DossierRow> replaced = writer.replace(new DossierRow(live, REWRITTEN, false));
        final Optional<DossierRow> refused = writer.replace(new DossierRow(hidden, REWRITTEN, false));

        assertThat(replaced).map(DossierRow::title).contains(REWRITTEN);
        assertThat(refused).as("a hidden row is matched by nothing").isEmpty();
        assertThat(softDelete.findDeleted(hidden)).map(DossierRow::title).contains(ORIGINAL);
    }

    @Test
    void shouldFailWithTheOptimisticLockingConflictWhenReplacingFromStaleVersion() {

        final UUID id = UUID.randomUUID();
        template.insert(new VersionedDossierRow(id, ORIGINAL, null, false));
        final VersionedDossierRow stale = Objects.requireNonNull(template.findById(id, VersionedDossierRow.class));
        template.update(new VersionedDossierRow(id, REWRITTEN, stale.version(), false));
        final JdbcConditionalWriter<VersionedDossierRow> writer
            = JdbcConditionalWriter.confinedToVisible(template, jdbc, VersionedDossierRow.class);

        assertThatThrownBy(() -> writer.replace(new VersionedDossierRow(id, "late", stale.version(), false)))
            .as("a stale replacement is the conflict it is, not an absent row")
            .isInstanceOf(OptimisticLockingFailureException.class);
    }

    @Test
    void shouldNotBringDeletedRowBackWhenEntityIsWrittenOver() {

        final UUID id = seed(ORIGINAL);
        final DossierRow stale = Objects.requireNonNull(template.findById(id, DossierRow.class));
        softDelete.markDeleted(id);

        template.update(new DossierRow(id, REWRITTEN, stale.deleted()));

        assertThat(softDelete.findVisible(id)).as("the flag is insert-only, so the write cannot clear it").isEmpty();
        assertThat(softDelete.findDeleted(id)).isPresent();
    }

    @Test
    void shouldInsertRowVisibleWhenSeeded() {

        final UUID id = seed(ORIGINAL);

        assertThat(softDelete.findVisible(id)).isPresent();
    }

    private UUID seed(final String title) {

        return template.insert(new DossierRow(UUID.randomUUID(), title, false)).id();
    }

    private JdbcAggregateExecutor aggregator(final boolean confined) {

        if (confined) {

            return JdbcAggregateExecutor.confinedToVisible(jdbc, this::mappedEntity);
        }
        return new JdbcAggregateExecutor(jdbc, this::mappedEntity);
    }

    private RelationalPersistentEntity<?> mappedEntity() {

        return template.getConverter().getMappingContext().getRequiredPersistentEntity(DossierRow.class);
    }

    private static FilterRequest titleIs(final String title) {

        return FilterRequest.of(FilterCriterion.of(TITLE, Operator.EQ, title));
    }

    /**
     * A soft-deleting row under optimistic locking.
     *
     * @param id      the primary key.
     * @param title   what the dossier is called.
     * @param version the optimistic-locking version.
     * @param deleted the insert-only soft-delete flag.
     */
    @Table("soft_versioned_dossier")
    record VersionedDossierRow(
        @Id UUID id, String title, @Version @Nullable Long version,
        @InsertOnlyProperty @Column("deleted") boolean deleted) {}

    /**
     * A soft-deleting row.
     *
     * @param id      the primary key.
     * @param title   what the dossier is called.
     * @param deleted the insert-only soft-delete flag.
     */
    @Table("soft_dossier")
    record DossierRow(@Id UUID id, String title, @InsertOnlyProperty @Column(DELETED_TITLE) boolean deleted) {}
}
