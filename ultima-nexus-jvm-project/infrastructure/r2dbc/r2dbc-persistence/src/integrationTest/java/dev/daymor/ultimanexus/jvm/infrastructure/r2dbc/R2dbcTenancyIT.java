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

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.r2dbc.test.autoconfigure.DataR2dbcTest;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.annotation.Id;
import org.springframework.data.r2dbc.core.R2dbcEntityOperations;
import org.springframework.data.r2dbc.core.R2dbcEntityTemplate;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.InsertOnlyProperty;
import org.springframework.data.relational.core.mapping.Table;
import org.springframework.data.relational.core.query.Criteria;
import org.springframework.data.relational.core.query.Query;
import org.springframework.data.relational.core.query.Update;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;
import reactor.util.context.Context;

import dev.daymor.ultimanexus.jvm.application.contract.filter.AggregateProjection;
import dev.daymor.ultimanexus.jvm.application.contract.filter.AggregateRequest;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.OffsetPageRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Order;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantContext;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantPropagation;
import dev.daymor.ultimanexus.jvm.application.exception.TenantRequiredException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Integration test of {@link R2dbcTenancy} against a live PostgreSQL: every statement the R2DBC runtime runs on a
 * tenant-scoped entity stays inside the tenant of the pipeline that subscribes it.
 *
 * <p>
 * Two tenants hold rows with the same titles (the table is unique per tenant, as the generated migration makes it).
 * Each case reads or writes as one tenant and asserts the other's rows are answered exactly as absent ones; the last
 * cases prove that a missing tenant fails closed, that the pipeline's tenant wins over the thread's, and that a helper
 * given operations that were never confined refuses a tenant-scoped entity.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@DataR2dbcTest
@SuppressWarnings("PMD.TooManyMethods")
class R2dbcTenancyIT {

    /** One tenant. */
    private static final String ACME = "acme";

    /** The other tenant. */
    private static final String GLOBEX = "globex";

    /** The title both tenants store. */
    private static final String SHARED_TITLE = "shared";

    /** The name stored in the table that belongs to no tenant. */
    private static final String SHARED_NAME = "shared name";

    /** The statement reading the tenant a row was stored under. */
    private static final String TENANT_OF_ROW = "SELECT tenant_id FROM tenant_ticket WHERE id = :id";

    /** The title only one tenant stores. */
    private static final String ACME_ONLY = "acme only";

    /** The title a rewrite stores. */
    private static final String REWRITTEN = "rewritten";

    /** The mapped property holding the title. */
    private static final String TITLE = "title";

    /** The mapped property holding the identifier. */
    private static final String ID = "id";

    /** The response key of the field-less count. */
    private static final String COUNT = "count";

    /** The page every list read asks for. */
    private static final FindAllQuery<TicketRow> FIRST_PAGE
        = FindAllQuery.of(new OffsetPageRequest(1L, 50, true), Order.unsorted());

    /** The autowired unconfined template. */
    @Autowired
    private R2dbcEntityTemplate template;

    /** The tenant bound to the thread. */
    private final SwitchableTenant thread = new SwitchableTenant();

    /** The row-level confined operations under test. */
    private R2dbcEntityOperations confined;

    @BeforeEach
    void setUp() {

        template.getDatabaseClient()
            .sql("CREATE TABLE IF NOT EXISTS tenant_ticket (id UUID PRIMARY KEY, title VARCHAR(64) NOT NULL, "
                + "tenant_id VARCHAR(255) NOT NULL, deleted BOOLEAN NOT NULL DEFAULT FALSE, "
                + "UNIQUE (tenant_id, title))")
            .then()
            .then(template.getDatabaseClient()
                .sql("CREATE TABLE IF NOT EXISTS shared_label (id UUID PRIMARY KEY, name VARCHAR(64) NOT NULL)")
                .then())
            .then(template.getDatabaseClient().sql("DELETE FROM tenant_ticket").then())
            .then(template.getDatabaseClient().sql("DELETE FROM shared_label").then())
            .block();
        confined = R2dbcTenancy.rowLevel(thread).confine(template);
    }

    @AfterEach
    void clearThread() {

        thread.clear();
    }

    @Test
    void shouldStampThePipelineTenantOnInsert() {

        final TicketRow stored = as(ACME, confined.insert(new TicketRow(SHARED_TITLE))).block();

        assertThat(stored).isNotNull();
        assertThat(template.getDatabaseClient()
            .sql(TENANT_OF_ROW)
            .bind(ID, stored.identifier())
            .map((row, meta) -> row.get(0, String.class))
            .one()
            .block()).isEqualTo(ACME);
    }

    @Test
    void shouldNotTakeTheTenantFromTheRowBeingInserted() {

        final TicketRow forged = new TicketRow(SHARED_TITLE);
        forged.forgeTenant(GLOBEX);

        as(ACME, confined.insert(forged)).block();

        assertThat(storedTenantOf(forged.identifier())).isEqualTo(ACME);
    }

    @Test
    void shouldAnswerAnotherTenantsRowAsMissingWhenReadingById() {

        final TicketRow mine = seed(ACME, SHARED_TITLE);

        StepVerifier.create(as(ACME, confined.selectOne(byId(mine), TicketRow.class)).map(TicketRow::heading))
            .expectNext(SHARED_TITLE)
            .verifyComplete();
        StepVerifier.create(as(GLOBEX, confined.selectOne(byId(mine), TicketRow.class))).verifyComplete();
        StepVerifier.create(as(GLOBEX, confined.exists(byId(mine), TicketRow.class)))
            .expectNext(false)
            .verifyComplete();
        StepVerifier.create(as(GLOBEX, confined.select(TicketRow.class).matching(byId(mine)).one())).verifyComplete();
        StepVerifier.create(as(GLOBEX, confined.select(TicketRow.class).matching(byId(mine)).first())).verifyComplete();
    }

    @Test
    void shouldHoldTheSameTitleForTwoTenantsAndRefuseItTwiceForOne() {

        seed(ACME, SHARED_TITLE);
        seed(GLOBEX, SHARED_TITLE);

        StepVerifier.create(as(ACME, confined.insert(new TicketRow(SHARED_TITLE))))
            .expectError(DuplicateKeyException.class)
            .verify();
    }

    @Test
    void shouldListAndCountOnlyTheTenantsRowsWhenAnotherTenantHoldsSome() {

        seed(ACME, SHARED_TITLE);
        seed(ACME, ACME_ONLY);
        seed(GLOBEX, SHARED_TITLE);
        final R2dbcQueryExecutor<TicketRow> executor = new R2dbcQueryExecutor<>(confined, TicketRow.class);

        StepVerifier.create(as(ACME, executor.findAll(FIRST_PAGE).map(TicketRow::heading).collectList()))
            .assertNext(titles -> assertThat(titles).containsExactlyInAnyOrder(SHARED_TITLE, ACME_ONLY))
            .verifyComplete();
        StepVerifier.create(as(GLOBEX, executor.findAll(FIRST_PAGE).map(TicketRow::heading).collectList()))
            .assertNext(titles -> assertThat(titles).containsExactly(SHARED_TITLE))
            .verifyComplete();
        StepVerifier.create(as(ACME, executor.count())).expectNext(2L).verifyComplete();
        StepVerifier.create(as(GLOBEX, executor.count())).expectNext(1L).verifyComplete();
        StepVerifier.create(as(GLOBEX, executor.countMatching(Criteria.where(TITLE).is(ACME_ONLY))))
            .expectNext(0L)
            .verifyComplete();
    }

    @Test
    void shouldStayInsideTheTenantWhenFilterIsCombinedWithOr() {

        seed(ACME, ACME_ONLY);
        seed(GLOBEX, SHARED_TITLE);
        final R2dbcQueryExecutor<TicketRow> executor = new R2dbcQueryExecutor<>(confined, TicketRow.class);
        final Criteria either = Criteria.where(TITLE).is(ACME_ONLY).or(TITLE).is(SHARED_TITLE);

        StepVerifier.create(as(GLOBEX, executor.findAllMatching(either, FIRST_PAGE).map(TicketRow::heading)))
            .expectNext(SHARED_TITLE)
            .verifyComplete();
    }

    @Test
    void shouldAggregateOnlyTheTenantsRows() {

        seed(ACME, SHARED_TITLE);
        seed(ACME, ACME_ONLY);
        seed(GLOBEX, SHARED_TITLE);
        final R2dbcAggregateExecutor<TicketRow> aggregates = new R2dbcAggregateExecutor<>(confined, TicketRow.class);
        final AggregateRequest count = AggregateRequest.of(List.of(AggregateProjection.parse("count()")), List.of());

        StepVerifier.create(as(ACME, aggregates.aggregate(count, FilterRequest.empty())))
            .assertNext(total -> assertThat(total).containsEntry(COUNT, 2L))
            .verifyComplete();
        StepVerifier.create(as(GLOBEX, aggregates.aggregateMatching(count, Criteria.empty())))
            .assertNext(total -> assertThat(total).containsEntry(COUNT, 1L))
            .verifyComplete();
    }

    @Test
    void shouldChangeNothingWhenAnotherTenantUpdatesOneRow() {

        final TicketRow mine = seed(ACME, SHARED_TITLE);
        final TicketRow rewrite = new TicketRow(mine.identifier(), REWRITTEN);

        StepVerifier.create(as(GLOBEX, confined.update(rewrite))).verifyComplete();
        StepVerifier
            .create(as(GLOBEX,
                confined.update(TicketRow.class).matching(byId(mine)).apply(Update.update(TITLE, REWRITTEN))))
            .expectNext(0L)
            .verifyComplete();
        StepVerifier.create(as(GLOBEX, confined.update(byId(mine), Update.update(TITLE, REWRITTEN), TicketRow.class)))
            .expectNext(0L)
            .verifyComplete();

        assertThat(titleOf(mine.identifier())).isEqualTo(SHARED_TITLE);
    }

    @Test
    void shouldUpdateTheRowWhenItsOwnTenantRewritesIt() {

        final TicketRow mine = seed(ACME, SHARED_TITLE);

        StepVerifier.create(as(ACME, confined.update(new TicketRow(mine.identifier(), REWRITTEN))))
            .expectNextCount(1L)
            .verifyComplete();

        assertThat(titleOf(mine.identifier())).isEqualTo(REWRITTEN);
        assertThat(storedTenantOf(mine.identifier())).isEqualTo(ACME);
    }

    @Test
    void shouldKeepTheRowWhenAnotherTenantDeletesIt() {

        final TicketRow mine = seed(ACME, SHARED_TITLE);

        StepVerifier.create(as(GLOBEX, confined.delete(mine))).verifyComplete();
        StepVerifier.create(as(GLOBEX, confined.delete(byId(mine), TicketRow.class))).expectNext(0L).verifyComplete();
        StepVerifier.create(as(GLOBEX, confined.delete(TicketRow.class).matching(byId(mine)).all()))
            .expectNext(0L)
            .verifyComplete();

        assertThat(titleOf(mine.identifier())).isEqualTo(SHARED_TITLE);

        StepVerifier.create(as(ACME, confined.delete(TicketRow.class).matching(byId(mine)).all()))
            .expectNext(1L)
            .verifyComplete();
    }

    @Test
    void shouldWriteConditionallyOnlyWithinTheTenant() {

        final TicketRow mine = seed(ACME, SHARED_TITLE);
        final R2dbcConditionalWriter<TicketRow> writer = new R2dbcConditionalWriter<>(confined, TicketRow.class);

        StepVerifier.create(as(GLOBEX, writer.updateIf(new TicketRow(mine.identifier(), REWRITTEN), Criteria.empty())))
            .verifyComplete();
        assertThat(titleOf(mine.identifier())).isEqualTo(SHARED_TITLE);

        StepVerifier.create(as(ACME, writer.updateIf(new TicketRow(mine.identifier(), REWRITTEN), Criteria.empty())))
            .expectNextCount(1L)
            .verifyComplete();
        assertThat(titleOf(mine.identifier())).isEqualTo(REWRITTEN);
    }

    @Test
    void shouldHideAndRestoreOnlyTheTenantsRows() {

        final TicketRow mine = seed(ACME, SHARED_TITLE);
        final R2dbcSoftDelete<TicketRow> trash = new R2dbcSoftDelete<>(confined, TicketRow.class);

        StepVerifier.create(as(GLOBEX, trash.markDeleted(idCriteria(mine)))).expectNext(0L).verifyComplete();
        StepVerifier.create(as(ACME, trash.markDeleted(idCriteria(mine)))).expectNext(1L).verifyComplete();
        StepVerifier.create(as(GLOBEX, trash.findDeleted(Criteria.empty()))).verifyComplete();
        StepVerifier.create(as(GLOBEX, trash.restore(idCriteria(mine)))).expectNext(0L).verifyComplete();
        StepVerifier.create(as(ACME, trash.findDeleted(Criteria.empty()).map(TicketRow::heading)))
            .expectNext(SHARED_TITLE)
            .verifyComplete();
    }

    @Test
    void shouldReadTheTenantFromThePipelineBeforeTheThread() {

        final TicketRow mine = seed(ACME, SHARED_TITLE);
        thread.set(GLOBEX);

        StepVerifier.create(as(ACME, confined.selectOne(byId(mine), TicketRow.class)))
            .expectNextCount(1L)
            .verifyComplete();
        StepVerifier.create(confined.selectOne(byId(mine), TicketRow.class)).verifyComplete();
    }

    @Test
    void shouldFallBackToTheThreadTenantWhenThePipelineNamesNone() {

        final TicketRow mine = seed(ACME, SHARED_TITLE);
        thread.set(ACME);

        StepVerifier.create(confined.selectOne(byId(mine), TicketRow.class)).expectNextCount(1L).verifyComplete();
    }

    @Test
    void shouldFailClosedWhenNoTenantIsBound() {

        final TicketRow mine = seed(ACME, SHARED_TITLE);
        final R2dbcQueryExecutor<TicketRow> executor = new R2dbcQueryExecutor<>(confined, TicketRow.class);

        StepVerifier.create(confined.selectOne(byId(mine), TicketRow.class))
            .expectError(TenantRequiredException.class)
            .verify();
        StepVerifier.create(confined.insert(new TicketRow("anonymous")))
            .expectError(TenantRequiredException.class)
            .verify();
        StepVerifier.create(confined.update(mine)).expectError(TenantRequiredException.class).verify();
        StepVerifier.create(confined.delete(TicketRow.class).matching(byId(mine)).all())
            .expectError(TenantRequiredException.class)
            .verify();
        StepVerifier.create(executor.findAll(FIRST_PAGE)).expectError(TenantRequiredException.class).verify();
        StepVerifier.create(executor.count()).expectError(TenantRequiredException.class).verify();
        StepVerifier.create(as("  ", confined.exists(byId(mine), TicketRow.class)))
            .expectError(TenantRequiredException.class)
            .verify();
    }

    @Test
    void shouldReadUnscopedEntityWithoutTenant() {

        template.insert(new LabelRow(UUID.randomUUID(), SHARED_NAME)).block();

        StepVerifier.create(confined.select(LabelRow.class).all().map(LabelRow::name))
            .expectNext(SHARED_NAME)
            .verifyComplete();
    }

    @Test
    void shouldRefuseHelperBuiltOverUnconfinedOperations() {

        assertThatThrownBy(() -> new R2dbcQueryExecutor<>(template, TicketRow.class))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("tenant-scoped");
        assertThatThrownBy(() -> new R2dbcSoftDelete<>(template, TicketRow.class))
            .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new R2dbcConditionalWriter<>(template, TicketRow.class))
            .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new R2dbcAggregateExecutor<>(template, TicketRow.class))
            .isInstanceOf(IllegalStateException.class);
        assertThat(new R2dbcQueryExecutor<>(R2dbcTenancy.none().confine(template), LabelRow.class)).isNotNull();
    }

    @Test
    void shouldRefuseStatementsThatNameNoEntity() {

        assertThatThrownBy(() -> confined.upsert(new TicketRow("upserted")))
            .isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> confined.upsert(TicketRow.class)).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void shouldRefuseToStampAnImmutableRow() {

        final R2dbcEntityOperations operations = R2dbcTenancy.rowLevel(thread).confine(template);

        StepVerifier.create(as(ACME, operations.insert(new FrozenRow(UUID.randomUUID(), "frozen", null))))
            .expectError(IllegalStateException.class)
            .verify();
    }

    @Test
    void shouldRequireTenantButAddNoPredicateUnderSchemaStrategy() {

        seed(ACME, ACME_ONLY);
        seed(GLOBEX, SHARED_TITLE);
        final R2dbcEntityOperations perSchema = R2dbcTenancy.schema(thread, TicketRow.class).confine(template);

        StepVerifier.create(as(ACME, perSchema.select(TicketRow.class).all().map(TicketRow::heading).collectList()))
            .assertNext(titles -> assertThat(titles).containsExactlyInAnyOrder(ACME_ONLY, SHARED_TITLE))
            .verifyComplete();
        StepVerifier.create(perSchema.select(TicketRow.class).all())
            .expectError(TenantRequiredException.class)
            .verify();
        StepVerifier.create(perSchema.select(LabelRow.class).all()).verifyComplete();
    }

    @Test
    void shouldNotWrapOperationsTwice() {

        assertThat(R2dbcTenancy.rowLevel(thread).confine(confined)).isSameAs(confined);
        assertThat(R2dbcTenancy.none().confine(template)).isSameAs(template);
    }

    private <T> Mono<T> as(final String tenant, final Mono<T> statement) {

        return statement.contextWrite(Context.of(TenantPropagation.CONTEXT_KEY, tenant));
    }

    private <T> Flux<T> as(final String tenant, final Flux<T> statement) {

        return statement.contextWrite(Context.of(TenantPropagation.CONTEXT_KEY, tenant));
    }

    private TicketRow seed(final String tenant, final String title) {

        return as(tenant, confined.insert(new TicketRow(title))).block();
    }

    private String titleOf(final UUID id) {

        return template.getDatabaseClient()
            .sql("SELECT title FROM tenant_ticket WHERE id = :id")
            .bind(ID, id)
            .map((row, meta) -> row.get(0, String.class))
            .one()
            .block();
    }

    private String storedTenantOf(final UUID id) {

        return template.getDatabaseClient()
            .sql(TENANT_OF_ROW)
            .bind(ID, id)
            .map((row, meta) -> row.get(0, String.class))
            .one()
            .block();
    }

    private static Query byId(final TicketRow row) {

        return Query.query(idCriteria(row));
    }

    private static Criteria idCriteria(final TicketRow row) {

        return Criteria.where(ID).is(row.identifier());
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

    /**
     * A tenant-scoped row, mapped as the generated entity is: the tenant is a marked, insert-only field.
     */
    @Table("tenant_ticket")
    static final class TicketRow {

        /** The primary key. */
        @Id
        private UUID id;

        /** What the ticket is called, unique per tenant. */
        @Column("title")
        private String title;

        /** The tenant the row belongs to, written on insert only. */
        @R2dbcTenantColumn
        @InsertOnlyProperty
        @Column("tenant_id")
        private @Nullable String tenantId;

        /** The insert-only soft-delete flag. */
        @InsertOnlyProperty
        @Column("deleted")
        private boolean deleted;

        /** The constructor Spring Data reads a row through. */
        private TicketRow() {

            this(UUID.randomUUID(), "");
        }

        TicketRow(final String title) {

            this(UUID.randomUUID(), title);
        }

        TicketRow(final UUID id, final String title) {

            this.id = id;
            this.title = title;
        }

        UUID identifier() {

            return id;
        }

        String heading() {

            return title;
        }

        void forgeTenant(final String tenant) {

            this.tenantId = tenant;
        }

        boolean isDeleted() {

            return deleted;
        }
    }

    /**
     * A tenant-scoped row that cannot be stamped.
     *
     * @param id       the identifier.
     * @param title    the title.
     * @param tenantId the tenant, which an immutable row cannot be given after it was built.
     */
    @Table("tenant_ticket")
    private record FrozenRow(
        @Id UUID id, @Column("title") String title,
        @R2dbcTenantColumn @InsertOnlyProperty @Column("tenant_id") @Nullable String tenantId) {}

    /**
     * A row of a table that belongs to no tenant.
     *
     * @param id   the identifier.
     * @param name the name.
     */
    @Table("shared_label")
    private record LabelRow(@Id UUID id, @Column("name") String name) {}
}
