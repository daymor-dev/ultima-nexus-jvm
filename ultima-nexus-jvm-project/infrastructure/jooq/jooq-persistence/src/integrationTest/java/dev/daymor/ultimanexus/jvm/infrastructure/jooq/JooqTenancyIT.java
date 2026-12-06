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

package dev.daymor.ultimanexus.jvm.infrastructure.jooq;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.SQLDialect;
import org.jooq.Table;
import org.jooq.impl.DSL;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.postgresql.ds.PGSimpleDataSource;
import org.testcontainers.postgresql.PostgreSQLContainer;

import dev.daymor.ultimanexus.jvm.annotation.Operator;
import dev.daymor.ultimanexus.jvm.application.contract.filter.AggregateProjection;
import dev.daymor.ultimanexus.jvm.application.contract.filter.AggregateRequest;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterCriterion;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.OffsetPageRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Order;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantContext;
import dev.daymor.ultimanexus.jvm.application.exception.TenantRequiredException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Integration test proving a {@link JooqQueryExecutor} confined by {@link JooqTenancy} reads only the current
 * tenant's rows, against a live PostgreSQL.
 *
 * <p>
 * Two tenants hold rows with the same titles. The page, the count, the condition-taking variants and the aggregate
 * each render their own statement; every one must carry the tenant predicate built when it runs, keep a disjunctive
 * filter inside it, and fail closed when no tenant is bound.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JooqTenancyIT {

    /** The table every test writes. */
    private static final String TABLE_NAME = "tenant_note";

    /** The title column and property. */
    private static final String TITLE = "title";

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

    /** The response key of the field-less count. */
    private static final String COUNT = "count";

    /** The offset page every list read asks for. */
    private static final FindAllQuery<NoteRow> FIRST_PAGE
        = FindAllQuery.of(new OffsetPageRequest(1L, 50, true), Order.unsorted());

    /** PostgreSQL container shared across the test methods. */
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18-alpine");

    /** The jOOQ context over the live container. */
    private static DSLContext dsl;

    /** The note table as the live database describes it. */
    private static Table<?> notes;

    /** The primary-key column. */
    private static Field<UUID> id;

    /** The title column. */
    private static Field<String> title;

    /** The tenant column. */
    private static Field<String> tenantId;

    /** The tenant bound to the test's thread. */
    private final SwitchableTenant tenant = new SwitchableTenant();

    /** The executor confined to the current tenant. */
    private JooqQueryExecutor<NoteRow> confined;

    @BeforeAll
    static void startDatabase() {

        POSTGRES.start();
        final PGSimpleDataSource dataSource = new PGSimpleDataSource();
        dataSource.setUrl(POSTGRES.getJdbcUrl());
        dataSource.setUser(POSTGRES.getUsername());
        dataSource.setPassword(POSTGRES.getPassword());
        dsl = DSL.using(dataSource, SQLDialect.POSTGRES);
        dsl.execute("CREATE TABLE "
            + TABLE_NAME
            + " (id UUID PRIMARY KEY, title VARCHAR(64) NOT NULL, tenant_id VARCHAR(255) NOT NULL, "
            + "CONSTRAINT uk_tenant_note_title UNIQUE (tenant_id, title))");
        notes = dsl.meta().getTables(TABLE_NAME).getFirst();
        id = notes.field("id", UUID.class);
        title = notes.field(TITLE, String.class);
        tenantId = notes.field("tenant_id", String.class);
    }

    @AfterAll
    static void stopDatabase() {

        POSTGRES.stop();
    }

    @BeforeEach
    void setUp() {

        dsl.deleteFrom(notes).execute();
        confined = new JooqQueryExecutor<>(dsl, notes, NoteRow.class).confinedTo(JooqTenancy.of(tenant), tenantId);
        seed(ACME, SHARED_TITLE);
        seed(ACME, ACME_ONLY);
        seed(GLOBEX, SHARED_TITLE);
    }

    @AfterEach
    void tearDown() {

        tenant.clear();
    }

    @Test
    void shouldKeepAnotherTenantsRowsOutOfPagesAndCounts() {

        tenant.set(GLOBEX);

        assertThat(confined.findAll(FIRST_PAGE).content()).extracting(NoteRow::tenantId).containsOnly(GLOBEX);
        assertThat(confined.findAll(FIRST_PAGE).totalElements()).isEqualTo(1L);
        assertThat(confined.count()).isEqualTo(1L);
        assertThat(confined.count(title.isNotNull())).isEqualTo(1L);
        assertThat(confined.findAll(title.isNotNull(), FIRST_PAGE).content()).hasSize(1);
    }

    @Test
    void shouldKeepDisjunctionInsideTheTenant() {

        final FilterRequest either = FilterRequest.of(List.of(FilterCriterion.of(TITLE, Operator.EQ, SHARED_TITLE),
            FilterCriterion.of(TITLE, Operator.EQ, ACME_ONLY)), true);

        tenant.set(GLOBEX);

        assertThat(confined.count(either)).isEqualTo(1L);
        assertThat(confined.findAll(either, FIRST_PAGE).content()).extracting(NoteRow::tenantId).containsOnly(GLOBEX);
    }

    @Test
    void shouldReadTheTenantWhenEachStatementRuns() {

        tenant.set(ACME);
        final long acme = confined.count();
        tenant.set(GLOBEX);
        final long globex = confined.count();

        assertThat(acme).isEqualTo(2L);
        assertThat(globex).isEqualTo(1L);
    }

    @Test
    void shouldTotalOnlyTheCurrentTenantsRowsWhenAggregating() {

        final AggregateRequest total
            = AggregateRequest.of(List.of(AggregateProjection.parse(COUNT_PROJECTION)), List.of());

        tenant.set(ACME);
        final List<Map<String, Object>> acme = confined.aggregate(total, FilterRequest.empty());

        assertThat(acme).singleElement().satisfies(row -> assertThat(row).containsEntry(COUNT, 2));
    }

    @Test
    void shouldMatchNoRowOfAnotherTenantThroughTheCondition() {

        final UUID acmeRow = seed(ACME, "acme second");
        final JooqTenancy tenancy = JooqTenancy.of(tenant);

        tenant.set(GLOBEX);

        assertThat(dsl.fetchExists(notes, id.eq(acmeRow).and(tenancy.condition(tenantId)))).isFalse();
        assertThat(tenancy.tenant()).isEqualTo(GLOBEX);
    }

    @Test
    void shouldFailClosedWhenNoTenantIsBound() {

        final AggregateRequest total
            = AggregateRequest.of(List.of(AggregateProjection.parse(COUNT_PROJECTION)), List.of());

        assertThatThrownBy(confined::count).isInstanceOf(TenantRequiredException.class);
        assertThatThrownBy(() -> confined.findAll(FIRST_PAGE)).isInstanceOf(TenantRequiredException.class);
        assertThatThrownBy(() -> confined.aggregate(total, FilterRequest.empty()))
            .isInstanceOf(TenantRequiredException.class);
        assertThatThrownBy(() -> JooqTenancy.of(tenant).condition(tenantId))
            .isInstanceOf(TenantRequiredException.class);
    }

    private static UUID seed(final String rowTenant, final String value) {

        final UUID key = UUID.randomUUID();
        dsl.insertInto(notes).set(id, key).set(title, value).set(tenantId, rowTenant).execute();
        return key;
    }

    /**
     * A row of the note table, as the executor maps it.
     *
     * @param id       the primary key.
     * @param title    what the note is called.
     * @param tenantId the tenant the row belongs to.
     */
    record NoteRow(UUID id, String title, String tenantId) {}

    /**
     * A tenant holder the test switches between tenants.
     */
    private static final class SwitchableTenant implements TenantContext {

        /** The bound tenant, empty when none is. */
        private final AtomicReference<@Nullable Object> bound = new AtomicReference<>();

        @Override
        public void set(final Object value) {

            bound.set(value);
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
