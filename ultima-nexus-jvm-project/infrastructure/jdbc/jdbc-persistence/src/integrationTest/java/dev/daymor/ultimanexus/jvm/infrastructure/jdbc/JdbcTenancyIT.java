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
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.JdbcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.IncorrectUpdateSemanticsDataAccessException;
import org.springframework.data.annotation.Id;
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
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantContext;
import dev.daymor.ultimanexus.jvm.application.exception.TenantRequiredException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Integration test of {@link JdbcTenancy} against a live PostgreSQL: every statement the Spring Data JDBC
 * runtime runs on a tenant-scoped entity stays inside the current tenant.
 *
 * <p>
 * Two tenants hold rows with the same titles (the table is unique per tenant, as the generated migration makes it).
 * Each case reads or writes as one tenant and asserts the other's rows are answered exactly as absent ones; the
 * last cases prove a missing tenant fails closed, and that a runtime helper not given the tenancy refuses a
 * tenant-scoped entity instead of reaching every tenant's rows.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@JdbcTest
@Import(JdbcConditionalWriterIT.ContainerConfig.class)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class JdbcTenancyIT {

    /** One tenant. */
    private static final String ACME = "acme";

    /** The other tenant. */
    private static final String GLOBEX = "globex";

    /** The title both tenants store. */
    private static final String SHARED_TITLE = "shared";

    /** The title only one tenant stores. */
    private static final String ACME_ONLY = "acme only";

    /** The field-less count projection. */
    private static final String COUNT_PROJECTION = "count()";

    /** The title a rewrite stores. */
    private static final String REWRITTEN = "rewritten";

    /** The mapped property holding the title. */
    private static final String TITLE = "title";

    /** The owner every seeded row carries. */
    private static final String OWNER = "alice";

    /** The response key of the field-less count. */
    private static final String COUNT = "count";

    /** The offset page every list read asks for. */
    private static final FindAllQuery<NoteRow> FIRST_PAGE
        = FindAllQuery.of(new OffsetPageRequest(1L, 50, true), Order.unsorted());

    /** The autowired Spring Data JDBC entry point. */
    @Autowired
    private JdbcAggregateOperations template;

    /** The autowired named-parameter operations. */
    @Autowired
    private NamedParameterJdbcOperations jdbc;

    /** The tenant bound to the test's thread. */
    private final SwitchableTenant tenant = new SwitchableTenant();

    /** The tenancy under test. */
    private JdbcTenancy tenancy;

    /** The confined aggregate operations. */
    private JdbcAggregateOperations confined;

    @BeforeEach
    void setUp() {

        jdbc.getJdbcOperations()
            .execute("CREATE TABLE IF NOT EXISTS tenant_note (id UUID PRIMARY KEY, title VARCHAR(64) NOT NULL, "
                + "owner VARCHAR(64) NOT NULL, deleted BOOLEAN NOT NULL DEFAULT FALSE, "
                + "tenant_id VARCHAR(255) NOT NULL, CONSTRAINT uk_tenant_note_title UNIQUE (tenant_id, title))");
        jdbc.getJdbcOperations().execute("DELETE FROM tenant_note");
        tenancy = JdbcTenancy.of(tenant);
        confined = tenancy.confine(template);
    }

    @AfterEach
    void tearDown() {

        tenant.clear();
    }

    @Test
    void shouldWriteTheCurrentTenantWhateverTheRowCarriesWhenInserting() {

        tenant.set(ACME);
        final NoteRow forged = new NoteRow(UUID.randomUUID(), SHARED_TITLE, OWNER);
        forged.tenantId = GLOBEX;

        confined.insert(forged);

        assertThat(storedTenantOf(forged.identifier())).isEqualTo(ACME);
    }

    @Test
    void shouldStoreTheSameUniqueValueOnceForEachTenant() {

        seed(ACME, SHARED_TITLE);
        seed(GLOBEX, SHARED_TITLE);

        tenant.set(ACME);

        assertThatThrownBy(() -> confined.insert(new NoteRow(UUID.randomUUID(), SHARED_TITLE, OWNER)))
            .as("the title is unique within a tenant")
            .isInstanceOf(DuplicateKeyException.class);
    }

    @Test
    void shouldAnswerAnotherTenantsRowAsAbsentWhenReadById() {

        final UUID acmeRow = seed(ACME, SHARED_TITLE);
        final UUID globexRow = seed(GLOBEX, SHARED_TITLE);

        tenant.set(GLOBEX);

        assertThat(confined.findById(acmeRow, NoteRow.class)).isNull();
        assertThat(confined.existsById(acmeRow, NoteRow.class)).isFalse();
        assertThat(confined.findAllById(List.of(acmeRow, globexRow), NoteRow.class)).extracting(NoteRow::identifier)
            .containsExactly(globexRow);
        assertThat(confined.findById(globexRow, NoteRow.class)).isNotNull();
    }

    @Test
    void shouldKeepAnotherTenantsRowsOutOfPagesAndCounts() {

        seed(ACME, SHARED_TITLE);
        seed(ACME, ACME_ONLY);
        final UUID globexRow = seed(GLOBEX, SHARED_TITLE);
        final JdbcQueryExecutor<NoteRow> executor
            = new JdbcQueryExecutor<>(confined, jdbc, this::mappedEntity, NoteRow.class);
        final FilterRequest either = FilterRequest.of(List.of(FilterCriterion.of(TITLE, Operator.EQ, SHARED_TITLE),
            FilterCriterion.of(TITLE, Operator.EQ, ACME_ONLY)), true);

        tenant.set(GLOBEX);

        assertThat(executor.findAll(FIRST_PAGE).content()).extracting(NoteRow::identifier).containsExactly(globexRow);
        assertThat(executor.findAll(FIRST_PAGE).totalElements()).isEqualTo(1L);
        assertThat(executor.count()).isEqualTo(1L);
        assertThat(executor.count(either)).as("a disjunction stays inside the tenant").isEqualTo(1L);
        assertThat(executor.findAll(either, FIRST_PAGE).content()).extracting(NoteRow::identifier)
            .containsExactly(globexRow);
        assertThat(confined.count(NoteRow.class)).isEqualTo(1L);
        assertThat(confined.findAll(NoteRow.class)).extracting(NoteRow::identifier).containsExactly(globexRow);
    }

    @Test
    void shouldTotalOnlyTheCurrentTenantsRowsWhenAggregating() {

        seed(ACME, SHARED_TITLE);
        seed(ACME, ACME_ONLY);
        seed(GLOBEX, SHARED_TITLE);
        final AggregateRequest total
            = AggregateRequest.of(List.of(AggregateProjection.parse(COUNT_PROJECTION)), List.of());
        final JdbcAggregateExecutor executor = new JdbcAggregateExecutor(jdbc, this::mappedEntity).confinedTo(tenancy);

        tenant.set(ACME);
        final List<Map<String, Object>> acme = executor.aggregate(total, FilterRequest.empty());
        tenant.set(GLOBEX);
        final List<Map<String, Object>> globex = executor.aggregate(total, FilterRequest.empty());

        assertThat(acme.getFirst()).containsEntry(COUNT, 2L);
        assertThat(globex.getFirst()).containsEntry(COUNT, 1L);
    }

    @Test
    void shouldRefuseToUpdateAnotherTenantsRowAndLeaveItUntouched() {

        final UUID acmeRow = seed(ACME, SHARED_TITLE);

        tenant.set(GLOBEX);

        assertThatThrownBy(() -> confined.update(new NoteRow(acmeRow, REWRITTEN, OWNER)))
            .isInstanceOf(IncorrectUpdateSemanticsDataAccessException.class);
        assertThat(storedTitleOf(acmeRow)).isEqualTo(SHARED_TITLE);
    }

    @Test
    void shouldNotOverwriteAnotherTenantsRowWhenUpsertingItsId() {

        final UUID acmeRow = seed(ACME, SHARED_TITLE);

        tenant.set(GLOBEX);

        assertThatThrownBy(() -> confined.upsert(new NoteRow(acmeRow, REWRITTEN, OWNER)))
            .as("an id another tenant holds is a conflict, never an overwrite")
            .isInstanceOf(DuplicateKeyException.class);
        assertThat(storedTitleOf(acmeRow)).isEqualTo(SHARED_TITLE);
        assertThat(storedTenantOf(acmeRow)).isEqualTo(ACME);
    }

    @Test
    void shouldLeaveAnotherTenantsRowInPlaceWhenDeletingIt() {

        final UUID acmeRow = seed(ACME, SHARED_TITLE);

        tenant.set(GLOBEX);
        confined.deleteById(acmeRow, NoteRow.class);
        confined.deleteAllById(List.of(acmeRow), NoteRow.class);
        confined.deleteAll(NoteRow.class);

        assertThat(storedTitleOf(acmeRow)).isEqualTo(SHARED_TITLE);
    }

    @Test
    void shouldMatchNoRowOfAnotherTenantWhenWritingConditionally() {

        final UUID acmeRow = seed(ACME, SHARED_TITLE);
        final UUID globexRow = seed(GLOBEX, SHARED_TITLE);
        final JdbcConditionalWriter<NoteRow> writer
            = new JdbcConditionalWriter<>(template, jdbc, NoteRow.class).confinedTo(tenancy);

        tenant.set(GLOBEX);
        final Optional<NoteRow> refused
            = writer.updateIf(new NoteRow(acmeRow, REWRITTEN, OWNER), FilterRequest.empty());
        final Optional<NoteRow> written
            = writer.updateIf(new NoteRow(globexRow, REWRITTEN, OWNER), FilterRequest.empty());

        assertThat(refused).isEmpty();
        assertThat(written).isPresent();
        assertThat(storedTitleOf(acmeRow)).isEqualTo(SHARED_TITLE);
        assertThat(storedTitleOf(globexRow)).isEqualTo(REWRITTEN);
    }

    @Test
    void shouldNotFlagOrRestoreAnotherTenantsRowWhenSoftDeleting() {

        final UUID acmeRow = seed(ACME, SHARED_TITLE);
        final JdbcSoftDelete<NoteRow> trash = new JdbcSoftDelete<>(template, jdbc, NoteRow.class).confinedTo(tenancy);

        tenant.set(GLOBEX);

        assertThat(trash.markDeleted(acmeRow)).isFalse();
        assertThat(trash.findVisible(acmeRow)).isEmpty();
        tenant.set(ACME);
        assertThat(trash.findVisible(acmeRow)).isPresent();
        assertThat(trash.markDeleted(acmeRow)).isTrue();
        tenant.set(GLOBEX);
        assertThat(trash.restore(acmeRow)).isFalse();
        assertThat(trash.findDeleted()).isEmpty();
    }

    @Test
    void shouldNotLockOrReachAnotherTenantsRowEvenForItsOwner() {

        final UUID acmeRow = seed(ACME, SHARED_TITLE);
        final JdbcOwnedRows<NoteRow> rows
            = new JdbcOwnedRows<>(template, jdbc, NoteRow.class, "owner", "").confinedTo(tenancy);
        final OwnershipScope alice = OwnershipScope.ownedOnly(OWNER);

        tenant.set(GLOBEX);

        assertThat(rows.findById(acmeRow, alice)).isEmpty();
        assertThat(rows.existsById(acmeRow, alice)).isFalse();
        assertThat(rows.lock(acmeRow, alice)).isFalse();
        assertThat(rows.eraseOwnedBy(OWNER)).isZero();
        assertThat(storedTitleOf(acmeRow)).isEqualTo(SHARED_TITLE);
    }

    @Test
    void shouldFailClosedWhenNoTenantIsBound() {

        seed(ACME, SHARED_TITLE);
        final JdbcAggregateExecutor executor = new JdbcAggregateExecutor(jdbc, this::mappedEntity).confinedTo(tenancy);
        final AggregateRequest total
            = AggregateRequest.of(List.of(AggregateProjection.parse(COUNT_PROJECTION)), List.of());

        assertThatThrownBy(() -> confined.findAll(NoteRow.class)).isInstanceOf(TenantRequiredException.class);
        assertThatThrownBy(() -> confined.count(NoteRow.class)).isInstanceOf(TenantRequiredException.class);
        assertThatThrownBy(() -> confined.insert(new NoteRow(UUID.randomUUID(), REWRITTEN, OWNER)))
            .isInstanceOf(TenantRequiredException.class);
        assertThatThrownBy(() -> executor.aggregate(total, FilterRequest.empty()))
            .isInstanceOf(TenantRequiredException.class);
    }

    @Test
    void shouldRefuseTenantScopedEntityWhenHelperWasGivenNoTenancy() {

        seed(ACME, SHARED_TITLE);
        final AggregateRequest total
            = AggregateRequest.of(List.of(AggregateProjection.parse(COUNT_PROJECTION)), List.of());
        tenant.set(ACME);

        assertThatThrownBy(
            () -> new JdbcAggregateExecutor(jdbc, this::mappedEntity).aggregate(total, FilterRequest.empty()))
            .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new JdbcSoftDelete<>(template, jdbc, NoteRow.class).markDeleted(UUID.randomUUID()))
            .isInstanceOf(IllegalStateException.class);
    }

    private UUID seed(final String rowTenant, final String title) {

        final UUID id = UUID.randomUUID();
        jdbc.getJdbcOperations()
            .update("INSERT INTO tenant_note (id, title, owner, tenant_id) VALUES (?, ?, ?, ?)", id, title, OWNER,
                rowTenant);
        return id;
    }

    private String storedTitleOf(final UUID id) {

        return jdbc.getJdbcOperations().queryForObject("SELECT title FROM tenant_note WHERE id = ?", String.class, id);
    }

    private String storedTenantOf(final UUID id) {

        return jdbc.getJdbcOperations()
            .queryForObject("SELECT tenant_id FROM tenant_note WHERE id = ?", String.class, id);
    }

    private RelationalPersistentEntity<?> mappedEntity() {

        return template.getConverter().getMappingContext().getRequiredPersistentEntity(NoteRow.class);
    }

    /**
     * A tenant-scoped row, mutable as the generated entity is.
     */
    @Table("tenant_note")
    static final class NoteRow {

        /** The primary key. */
        @Id
        private final UUID id;

        /** What the note is called, unique per tenant. */
        private final String title;

        /** The subject owning the row. */
        private final String owner;

        /** The insert-only soft-delete flag. */
        @InsertOnlyProperty
        private boolean deleted;

        /** The tenant the row belongs to, written on insert only. */
        @JdbcTenantColumn
        @InsertOnlyProperty
        @Column("tenant_id")
        private @Nullable String tenantId;

        NoteRow(final UUID id, final String title, final String owner) {

            this.id = id;
            this.title = title;
            this.owner = owner;
        }

        UUID identifier() {

            return id;
        }
    }

    /**
     * A tenant holder the test switches between tenants.
     */
    private static final class SwitchableTenant implements TenantContext {

        /** The bound tenant, empty when none is. */
        private final AtomicReference<@Nullable Object> bound = new AtomicReference<>();

        @Override
        public void set(final Object tenant) {

            bound.set(tenant);
        }

        @Override
        public Optional<Object> getCurrentTenant() {

            return Optional.ofNullable(bound.get());
        }

        @Override
        public void clear() {

            bound.set(null);
        }
    }
}
