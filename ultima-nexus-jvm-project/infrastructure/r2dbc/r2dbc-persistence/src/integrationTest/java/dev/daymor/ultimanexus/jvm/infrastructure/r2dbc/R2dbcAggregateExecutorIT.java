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
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.r2dbc.test.autoconfigure.DataR2dbcTest;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Transient;
import org.springframework.data.r2dbc.core.R2dbcEntityTemplate;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;
import org.springframework.data.relational.core.query.Criteria;
import reactor.test.StepVerifier;

import dev.daymor.ultimanexus.jvm.annotation.Operator;
import dev.daymor.ultimanexus.jvm.application.contract.filter.AggregateProjection;
import dev.daymor.ultimanexus.jvm.application.contract.filter.AggregateRequest;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterCriterion;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

/**
 * Integration test proving {@link R2dbcAggregateExecutor} runs real grouped SQL
 * against a live Postgres database through the R2DBC layer slice.
 *
 * <p>
 * The table maps its region onto a column named differently from the property, so
 * the assertions also prove the grouping clause and projections are written from
 * the mapping metadata rather than from the request's field names.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@DataR2dbcTest
class R2dbcAggregateExecutorIT {

    /** The group-by property exercised across the assertions. */
    private static final String REGION = "region";

    /** The column the region property is mapped to. */
    private static final String REGION_COLUMN = "sales_region";

    /** The region shared by the first two seeded rows. */
    private static final String NORTH = "NORTH";

    /** The region of the third seeded row. */
    private static final String SOUTH = "SOUTH";

    /** The field-less row count projection. */
    private static final AggregateProjection COUNT_ROWS = AggregateProjection.parse("count()");

    /** The response key of the field-less row count. */
    private static final String COUNT_KEY = "count";

    /** How many rows the fixture seeds. */
    private static final long SEEDED_ROWS = 3L;

    /** The first north row's amount. */
    private static final int NORTH_FIRST = 10;

    /** The second north row's amount. */
    private static final int NORTH_SECOND = 30;

    /** The single south row's amount. */
    private static final int SOUTH_ONLY = 5;

    /** The seeded amounts summed over the north region. */
    private static final long NORTH_TOTAL = NORTH_FIRST + NORTH_SECOND;

    /** The seeded amount of the single south row. */
    private static final long SOUTH_TOTAL = SOUTH_ONLY;

    /** The relationship-valued group-by path exercised by the foreign-key assertions. */
    private static final String TRACK = "track";

    /** The first seeded track. */
    private static final UUID TRACK_ONE = UUID.fromString("00000000-0000-0000-0000-000000000001");

    /** The second seeded track. */
    private static final UUID TRACK_TWO = UUID.fromString("00000000-0000-0000-0000-000000000002");

    /** The autowired reactive template the executor runs against. */
    @Autowired
    private R2dbcEntityTemplate template;

    /** The executor under test, bound to the seeded table. */
    private R2dbcAggregateExecutor<SaleRow> executor;

    @BeforeEach
    void setUp() {

        template.getDatabaseClient()
            .sql("CREATE TABLE IF NOT EXISTS sale (id UUID PRIMARY KEY, sales_region VARCHAR(16), amount INTEGER)")
            .then()
            .then(template.getDatabaseClient().sql("DELETE FROM sale").then())
            .block();
        seed(NORTH, NORTH_FIRST);
        seed(NORTH, NORTH_SECOND);
        seed(SOUTH, SOUTH_ONLY);
        executor = new R2dbcAggregateExecutor<>(template, SaleRow.class);
    }

    @Test
    void shouldEmitOneTotalRowWhenNoGroupRequested() {

        final AggregateRequest aggregate = AggregateRequest.of(List.of(COUNT_ROWS), List.of());

        StepVerifier.create(executor.aggregate(aggregate, FilterRequest.empty()))
            .assertNext(row -> assertThat(row).containsEntry(COUNT_KEY, SEEDED_ROWS))
            .verifyComplete();
    }

    @Test
    void shouldEmitOneRowPerGroupWhenGroupedByMappedColumn() {

        final AggregateRequest aggregate = AggregateRequest.of(List.of(COUNT_ROWS), List.of(REGION));

        StepVerifier.create(executor.aggregate(aggregate, FilterRequest.empty()).collectList())
            .assertNext(rows -> assertThat(rows).extracting(row -> row.get(REGION), row -> row.get(COUNT_KEY))
                .containsExactlyInAnyOrder(tuple(NORTH, 2L), tuple(SOUTH, 1L)))
            .verifyComplete();
    }

    @Test
    void shouldSumFieldPerGroupWhenFieldProjectionRequested() {

        final AggregateRequest aggregate
            = AggregateRequest.of(List.of(AggregateProjection.parse("total:amount.sum()")), List.of(REGION));

        StepVerifier.create(executor.aggregate(aggregate, FilterRequest.empty()).collectList())
            .assertNext(rows -> assertThat(rows).extracting(row -> row.get(REGION), row -> row.get("total"))
                .containsExactlyInAnyOrder(tuple(NORTH, NORTH_TOTAL), tuple(SOUTH, SOUTH_TOTAL)))
            .verifyComplete();
    }

    @Test
    void shouldAggregateOnlyMatchingRowsWhenFiltered() {

        final AggregateRequest aggregate = AggregateRequest.of(List.of(COUNT_ROWS), List.of(REGION));
        final FilterRequest filter = FilterRequest.of(FilterCriterion.of("amount", Operator.GTE, 10));

        StepVerifier.create(executor.aggregate(aggregate, filter))
            .assertNext(row -> assertThat(row).containsEntry(REGION, NORTH).containsEntry(COUNT_KEY, 2L))
            .verifyComplete();
    }

    @Test
    void shouldAggregateOnlyCriteriaRowsWhenCallerComposedCriteria() {

        final AggregateRequest aggregate = AggregateRequest.of(List.of(COUNT_ROWS), List.of());

        StepVerifier.create(executor.aggregateMatching(aggregate, Criteria.where(REGION_COLUMN).is(SOUTH)))
            .assertNext(row -> assertThat(row).containsEntry(COUNT_KEY, 1L))
            .verifyComplete();
    }

    @Test
    void shouldGroupByForeignKeyColumnWhenPathNamesRelationship() {

        template.getDatabaseClient()
            .sql("CREATE TABLE IF NOT EXISTS play (id UUID PRIMARY KEY, track_id UUID)")
            .then()
            .then(template.getDatabaseClient().sql("DELETE FROM play").then())
            .block();
        template.insert(new PlayRow(UUID.randomUUID(), TRACK_ONE, null)).block();
        template.insert(new PlayRow(UUID.randomUUID(), TRACK_ONE, null)).block();
        template.insert(new PlayRow(UUID.randomUUID(), TRACK_TWO, null)).block();
        final AggregateRequest aggregate = AggregateRequest.of(List.of(COUNT_ROWS), List.of(TRACK));

        StepVerifier
            .create(new R2dbcAggregateExecutor<>(template, PlayRow.class).aggregate(aggregate, FilterRequest.empty())
                .collectList())
            .assertNext(rows -> assertThat(rows).extracting(row -> row.get(TRACK), row -> row.get(COUNT_KEY))
                .containsExactlyInAnyOrder(tuple(TRACK_ONE, 2L), tuple(TRACK_TWO, 1L)))
            .verifyComplete();
    }

    @Test
    void shouldSignalInvalidInputWhenFieldIsNotMapped() {

        final AggregateRequest aggregate = AggregateRequest.of(List.of(COUNT_ROWS), List.of("missing"));

        StepVerifier.create(executor.aggregate(aggregate, FilterRequest.empty()))
            .expectError(InvalidInputException.class)
            .verify();
    }

    @Test
    void shouldSignalInvalidInputWhenNoProjectionRequested() {

        final AggregateRequest aggregate = AggregateRequest.of(List.of(), List.of(REGION));

        StepVerifier.create(executor.aggregate(aggregate, FilterRequest.empty()))
            .expectError(InvalidInputException.class)
            .verify();
    }

    private void seed(final String region, final int amount) {

        template.insert(new SaleRow(UUID.randomUUID(), region, amount)).block();
    }

    /**
     * A minimal R2DBC-mapped row whose region column is named apart from its
     * property.
     *
     * @param id     the primary key.
     * @param region the sales region, mapped to {@code sales_region}.
     * @param amount the sale amount.
     */
    @Table("sale")
    private record SaleRow(@Id UUID id, @Column(REGION_COLUMN) String region, int amount) {}

    /**
     * A row shaped like a generated entity: the relationship is transient and its
     * foreign key is the mapped field beside it.
     *
     * @param id      the primary key.
     * @param trackId the foreign key column of the relationship.
     * @param track   the transient relationship.
     */
    @Table("play")
    private record PlayRow(@Id UUID id, @Column("track_id") UUID trackId, @Transient Object track) {}
}
