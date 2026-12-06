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
import java.util.UUID;

import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.SQLDialect;
import org.jooq.Table;
import org.jooq.impl.DSL;
import org.junit.jupiter.api.AfterAll;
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

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration test proving a {@link JooqQueryExecutor} built with the soft-delete restriction as its standing
 * condition leaves the trash out of every read it runs, against a live PostgreSQL.
 *
 * <p>
 * The page, the count, the condition-taking variants the link surface uses and the aggregate each reach the table
 * through a different statement, and a filter combined with {@code OR} could widen any of them past a restriction
 * appended to its end. The cases pin each of those paths, and the executor built without a standing condition as the
 * contrast: it still sees every row.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JooqSoftDeleteIT {

    /** The table every test writes. */
    private static final String TABLE_NAME = "soft_dossier";

    /** The title column and property. */
    private static final String TITLE = "title";

    /** The soft-delete flag column. */
    private static final String DELETED = "deleted";

    /** The title of the dossier a case deletes. */
    private static final String DELETED_TITLE = "doomed";

    /** The title of the dossier a case leaves live. */
    private static final String LIVE_TITLE = "live";

    /** The response key of the field-less count. */
    private static final String COUNT = "count";

    /** The offset page every list read asks for. */
    private static final FindAllQuery<DossierRow> FIRST_PAGE
        = FindAllQuery.of(new OffsetPageRequest(1L, 50, true), Order.unsorted());

    /** PostgreSQL container shared across the test methods. */
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18-alpine");

    /** The jOOQ context over the live container. */
    private static DSLContext dsl;

    /** The dossier table as the live database describes it. */
    private static Table<?> dossiers;

    /** The primary-key column. */
    private static Field<UUID> id;

    /** The title column. */
    private static Field<String> title;

    /** The soft-delete flag column. */
    private static Field<Boolean> deleted;

    /** The executor confined to the visible rows. */
    private JooqQueryExecutor<DossierRow> confined;

    /** The executor with no standing condition. */
    private JooqQueryExecutor<DossierRow> unconfined;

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
            + " (id UUID PRIMARY KEY, title VARCHAR(64) NOT NULL, deleted BOOLEAN NOT NULL)");
        dossiers = dsl.meta().getTables(TABLE_NAME).getFirst();
        id = dossiers.field("id", UUID.class);
        title = dossiers.field(TITLE, String.class);
        deleted = dossiers.field(DELETED, Boolean.class);
    }

    @AfterAll
    static void stopDatabase() {

        POSTGRES.stop();
    }

    @BeforeEach
    void setUp() {

        dsl.deleteFrom(dossiers).execute();
        confined = new JooqQueryExecutor<>(dsl, dossiers, DossierRow.class, deleted.isFalse());
        unconfined = new JooqQueryExecutor<>(dsl, dossiers, DossierRow.class);
    }

    @Test
    void shouldLeaveTheTrashOutOfPagesAndCountsWhenConfined() {

        seedDeletedAndLive();

        assertThat(confined.findAll(FIRST_PAGE).content()).extracting(DossierRow::title).containsExactly(LIVE_TITLE);
        assertThat(confined.count()).isEqualTo(1L);
        assertThat(confined.count(titleIs(DELETED_TITLE))).as("a filter cannot reach into the trash").isZero();
        assertThat(confined.findAll(titleIs(DELETED_TITLE), FIRST_PAGE).content()).isEmpty();
    }

    @Test
    void shouldLeaveTheTrashOutOfConditionTakingReadsWhenConfined() {

        seedDeletedAndLive();

        assertThat(confined.count(title.isNotNull())).isEqualTo(1L);
        assertThat(confined.findAll(title.isNotNull(), FIRST_PAGE).content()).extracting(DossierRow::title)
            .containsExactly(LIVE_TITLE);
    }

    @Test
    void shouldKeepDisjunctionInsideTheRestrictionWhenConfined() {

        seedDeletedAndLive();
        final FilterRequest either = FilterRequest.of(List.of(FilterCriterion.of(TITLE, Operator.EQ, DELETED_TITLE),
            FilterCriterion.of(TITLE, Operator.EQ, LIVE_TITLE)), true);

        assertThat(confined.findAll(either, FIRST_PAGE).content()).extracting(DossierRow::title)
            .containsExactly(LIVE_TITLE);
        assertThat(confined.count(either)).isEqualTo(1L);
    }

    @Test
    void shouldLeaveTheTrashOutOfAggregatesWhenConfined() {

        seedDeletedAndLive();
        final AggregateRequest total = AggregateRequest.of(List.of(AggregateProjection.parse("count()")), List.of());

        final List<Map<String, Object>> visible = confined.aggregate(total, FilterRequest.empty());
        final List<Map<String, Object>> everything = unconfined.aggregate(total, FilterRequest.empty());

        assertThat(visible).singleElement().satisfies(row -> assertThat(row).containsEntry(COUNT, 1));
        assertThat(everything).singleElement().satisfies(row -> assertThat(row).containsEntry(COUNT, 2));
    }

    @Test
    void shouldSeeEveryRowWhenNoStandingCondition() {

        seedDeletedAndLive();

        assertThat(unconfined.count()).isEqualTo(2L);
        assertThat(unconfined.findAll(FIRST_PAGE).content()).hasSize(2);
    }

    private void seedDeletedAndLive() {

        dsl.insertInto(dossiers).set(id, UUID.randomUUID()).set(title, DELETED_TITLE).set(deleted, true).execute();
        dsl.insertInto(dossiers).set(id, UUID.randomUUID()).set(title, LIVE_TITLE).set(deleted, false).execute();
    }

    private static FilterRequest titleIs(final String value) {

        return FilterRequest.of(FilterCriterion.of(TITLE, Operator.EQ, value));
    }

    /**
     * A row of the dossier table, as the executor maps it.
     *
     * @param id      the primary key.
     * @param title   what the dossier is called.
     * @param deleted the soft-delete flag.
     */
    record DossierRow(UUID id, String title, boolean deleted) {}
}
