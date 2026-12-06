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
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.data.mapping.PersistentPropertyAccessor;
import org.springframework.data.relational.core.mapping.RelationalPersistentEntity;
import org.springframework.data.relational.core.mapping.RelationalPersistentProperty;
import org.springframework.data.relational.core.query.Criteria;
import org.springframework.data.relational.core.query.Query;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;

import dev.daymor.ultimanexus.jvm.annotation.Operator;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterCriterion;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.filter.RelationshipFilters;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.CursorPageRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.OffsetPageRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Order;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Page;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.PageRequest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.BDDMockito.willReturn;
import static org.mockito.Mockito.times;

/**
 * Unit tests for {@link JdbcQueryExecutor}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class JdbcQueryExecutorTest {

    /** A path reaching through the to-one relationship. */
    private static final String DOCK_NAME = "dock.name";

    /** The to-one relationship. */
    private static final String DOCK = "dock";

    /** The foreign key the to-one relationship is held in. */
    private static final String DOCK_ID = "dock_id";

    /** A leaf value of the related row. */
    private static final String NORTH = "North";

    /** The page size the offset requests ask for. */
    private static final int PAGE_SIZE = 20;

    /** The one-based page number the offset requests ask for. */
    private static final long PAGE = 3L;

    /** The 0-indexed row offset {@link #PAGE} resolves to. */
    private static final long EXPECTED_OFFSET = (PAGE - 1) * PAGE_SIZE;

    /** How many statements the confined executor runs in the standing-criteria case. */
    private static final int STATEMENTS = 4;

    /** The row count the count surface is stubbed to return. */
    private static final long TOTAL = 7L;

    /** The blocking Spring Data JDBC entry point. */
    @Mock
    private JdbcAggregateOperations operations;

    /** The named-parameter operations backing the full-text search. */
    @Mock
    private NamedParameterJdbcOperations jdbc;

    /** The mapping metadata supplying keyset property values. */
    @Mock
    private RelationalPersistentEntity<?> mappedEntity;

    /** The mapped id property the cursor token is built from. */
    @Mock
    private RelationalPersistentProperty idProperty;

    /** Reads the id value off a row when building a cursor token. */
    @Mock
    private PersistentPropertyAccessor<BerthRow> accessor;

    /** Captures the query the executor hands to Spring Data. */
    @Captor
    private ArgumentCaptor<Query> queryCaptor;

    @Test
    void shouldTranslateOffsetRequestToLimitAndOffsetWhenFindingAll() {

        willReturn(List.of()).given(operations).findAll(any(Query.class), eq(BerthRow.class));

        executor().findAll(offsetQuery());

        then(operations).should().findAll(queryCaptor.capture(), eq(BerthRow.class));
        assertThat(queryCaptor.getValue().getLimit()).as("LIMIT").isEqualTo(PAGE_SIZE);
        assertThat(queryCaptor.getValue().getOffset()).as("OFFSET").isEqualTo(EXPECTED_OFFSET);
    }

    @Test
    void shouldAppendIdTiebreakerToSortWhenFindingAll() {

        willReturn(List.of()).given(operations).findAll(any(Query.class), eq(BerthRow.class));

        executor().findAll(offsetQuery());

        then(operations).should().findAll(queryCaptor.capture(), eq(BerthRow.class));
        assertThat(queryCaptor.getValue().getSort().getOrderFor("id")).as("id tiebreaker").isNotNull();
    }

    @Test
    void shouldDelegateCountToAggregateOperationsWhenCounting() {

        given(operations.count(any(Query.class), eq(BerthRow.class))).willReturn(TOTAL);

        final long total = executor().count();

        assertThat(total).isEqualTo(TOTAL);
    }

    @Test
    void shouldConjoinStandingCriteriaToEveryReadWhenConfined() {

        willReturn(List.of()).given(operations).findAll(any(Query.class), eq(BerthRow.class));
        given(operations.count(any(Query.class), eq(BerthRow.class))).willReturn(TOTAL);
        final JdbcQueryExecutor<BerthRow> confined = confinedExecutor();

        confined.findAll(offsetQuery());
        confined.count();
        confined.countMatching(northBerths());
        confined.findAllMatching(northBerths(), offsetQuery());

        then(operations).should(times(2)).findAll(queryCaptor.capture(), eq(BerthRow.class));
        then(operations).should(times(2)).count(queryCaptor.capture(), eq(BerthRow.class));
        assertThat(queryCaptor.getAllValues()).as("every statement carries the standing restriction")
            .hasSize(STATEMENTS)
            .allSatisfy(query -> assertThat(query.getCriteria().orElseThrow().toString()).contains("deleted"));
    }

    @Test
    void shouldLeaveReadsUnconfinedWhenNoStandingCriteria() {

        given(operations.count(any(Query.class), eq(BerthRow.class))).willReturn(TOTAL);

        executor().count();

        then(operations).should().count(queryCaptor.capture(), eq(BerthRow.class));
        assertThat(queryCaptor.getValue().getCriteria()).as("no restriction")
            .hasValueSatisfying(criteria -> assertThat(criteria.isEmpty()).isTrue());
    }

    @Test
    void shouldFilterOnTheForeignKeyOfTheRelatedRowsWhenThePathReachesThroughToOne() {

        willReturn(List.of()).given(operations).findAll(any(Query.class), eq(BerthRow.class));
        final UUID dock = UUID.randomUUID();
        final FilterRequest request = FilterRequest.of(FilterCriterion.of(DOCK_NAME, Operator.EQ, NORTH));

        relatingExecutor(List.of(dock)).findAll(request, offsetQuery());

        then(operations).should().findAll(queryCaptor.capture(), eq(BerthRow.class));
        assertThat(queryCaptor.getValue().getCriteria().orElseThrow().toString()).contains(DOCK_ID).contains("IN");
    }

    @Test
    void shouldMatchNoRowWhenNoRelatedRowSatisfiesThePath() {

        willReturn(List.of()).given(operations).findAll(any(Query.class), eq(BerthRow.class));
        final FilterRequest request = FilterRequest.of(FilterCriterion.of(DOCK_NAME, Operator.EQ, "Nowhere"));

        relatingExecutor(List.of()).findAll(request, offsetQuery());

        then(operations).should().findAll(queryCaptor.capture(), eq(BerthRow.class));
        assertThat(queryCaptor.getValue().getCriteria().orElseThrow().toString()).contains("id IS NULL");
    }

    @Test
    void shouldResolveThePathBeforeCounting() {

        given(operations.count(any(Query.class), eq(BerthRow.class))).willReturn(TOTAL);
        final UUID dock = UUID.randomUUID();

        relatingExecutor(List.of(dock)).count(FilterRequest.of(FilterCriterion.of(DOCK_NAME, Operator.EQ, NORTH)));

        then(operations).should().count(queryCaptor.capture(), eq(BerthRow.class));
        assertThat(queryCaptor.getValue().getCriteria().orElseThrow().toString()).contains(DOCK_ID);
    }

    @Test
    void shouldReverseRowsWhenWalkingCursorBackwards() {

        final BerthRow first = new BerthRow();
        final BerthRow second = new BerthRow();
        willReturn(List.of(first, second)).given(operations).findAll(any(Query.class), eq(BerthRow.class));

        givenCursorTokenSource();

        final Page<BerthRow> page
            = executor().findAll(FilterRequest.empty(), cursorQuery(PageRequest.Mode.CURSOR_PREVIOUS));

        assertThat(page.content()).as("backwards walk is flipped back into declared order")
            .containsExactly(second, first);
    }

    @Test
    void shouldKeepRowOrderWhenWalkingCursorForwards() {

        final BerthRow first = new BerthRow();
        final BerthRow second = new BerthRow();
        willReturn(List.of(first, second)).given(operations).findAll(any(Query.class), eq(BerthRow.class));

        givenCursorTokenSource();

        final Page<BerthRow> page
            = executor().findAll(FilterRequest.empty(), cursorQuery(PageRequest.Mode.CURSOR_NEXT));

        assertThat(page.content()).as("forwards walk keeps database order").containsExactly(first, second);
    }

    // The cursor page reads each row's id through the mapping metadata to build its token.
    private void givenCursorTokenSource() {

        willReturn(idProperty).given(mappedEntity).getPersistentProperty("id");
        willReturn(accessor).given(mappedEntity).getPropertyAccessor(any());
        given(accessor.getProperty(idProperty)).willReturn(UUID.randomUUID());
    }

    private static Criteria northBerths() {

        return Criteria.where("berth").is("north");
    }

    private JdbcQueryExecutor<BerthRow> confinedExecutor() {

        return new JdbcQueryExecutor<>(operations, jdbc, () -> mappedEntity, BerthRow.class, JdbcSoftDelete.visible());
    }

    private JdbcQueryExecutor<BerthRow> relatingExecutor(final List<Object> relatedIds) {

        final RelationshipFilters.RelatedRows docks = (filter, limit) -> relatedIds;
        return new JdbcQueryExecutor<>(operations, jdbc, () -> mappedEntity, BerthRow.class, Criteria.empty(),
            RelationshipFilters.builder().toOne(DOCK).build(), JdbcRelationshipLookups.of(jdbc, Map.of(DOCK, docks)));
    }

    private JdbcQueryExecutor<BerthRow> executor() {

        return new JdbcQueryExecutor<>(operations, jdbc, () -> mappedEntity, BerthRow.class);
    }

    private static FindAllQuery<BerthRow> offsetQuery() {

        return FindAllQuery.of(new OffsetPageRequest(PAGE, PAGE_SIZE, false), Order.unsorted());
    }

    private static FindAllQuery<BerthRow> cursorQuery(final PageRequest.Mode mode) {

        final PageRequest.Cursor boundary = PageRequest.Cursor.forKeyset(Map.of("id", "1"));
        return FindAllQuery.of(new CursorPageRequest(1L, PAGE_SIZE, false, mode, boundary), Order.unsorted());
    }

    /** The mapped entity stand-in the executor reads rows into. */
    static final class BerthRow {}
}
