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

import java.util.Map;

import org.jooq.DSLContext;
import org.jooq.Record;
import org.jooq.SQLDialect;
import org.jooq.Table;
import org.jooq.impl.DSL;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.pagination.CursorPageRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Order;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.PageRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Sort;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link JooqPageOrdering}'s keyset seek: a cursor page holds exactly the rows that follow (or precede)
 * the boundary row in the requested order, the id breaking ties.
 *
 * <p>
 * A seek that compared each key on its own ({@code code > 'b' OR id > 'x'}) let a row with a smaller code through
 * whenever its random id was larger than the boundary's, so a page past the end of the data came back non-empty.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JooqPageOrderingTest {

    /** The sort column. */
    private static final String CODE = "code";

    /** Renders conditions in the dialect the stores run. */
    private static final DSLContext DSL_CONTEXT = DSL.using(SQLDialect.POSTGRES);

    /** The ordered table. */
    private static final Table<? extends Record> LEDGER
        = DSL_CONTEXT.meta("create table ledger (id varchar, code varchar)").getTables().get(0);

    /** The boundary row's cursor: code then id. */
    private static final PageRequest.Cursor BOUNDARY = PageRequest.Cursor.forKeyset(Map.of(CODE, "b", "id", "x"));

    /** The page size the requests ask for. */
    private static final int SIZE = 3;

    @Test
    @DisplayName("An after cursor on an ascending sort seeks past the boundary on the sort key, then on the id")
    void shouldSeekLexicographicallyWhenCursorFollowsAscendingSort() {

        // Arrange
        final JooqPageOrdering<Object> ordering = new JooqPageOrdering<>(LEDGER);
        final CursorPageRequest request = (CursorPageRequest) PageRequest.afterCursor(BOUNDARY, 1, SIZE, false);

        // Act
        final String sql = DSL_CONTEXT.renderInlined(ordering.seekCondition(request, Order.by(Sort.asc(CODE))));

        // Assert
        assertThat(sql).isEqualTo("(ledger.code > 'b' or (ledger.code = 'b' and ledger.id > 'x'))");
    }

    @Test
    @DisplayName("An after cursor on a descending sort seeks below the boundary on the sort key, above it on the id")
    void shouldSeekBelowBoundaryWhenCursorFollowsDescendingSort() {

        // Arrange
        final JooqPageOrdering<Object> ordering = new JooqPageOrdering<>(LEDGER);
        final CursorPageRequest request = (CursorPageRequest) PageRequest.afterCursor(BOUNDARY, 1, SIZE, false);

        // Act
        final String sql = DSL_CONTEXT.renderInlined(ordering.seekCondition(request, Order.by(Sort.desc(CODE))));

        // Assert
        assertThat(sql).isEqualTo("(ledger.code < 'b' or (ledger.code = 'b' and ledger.id > 'x'))");
    }

    @Test
    @DisplayName("A before cursor seeks the rows preceding the boundary in the requested order")
    void shouldSeekBeforeBoundaryWhenCursorPrecedesAscendingSort() {

        // Arrange
        final JooqPageOrdering<Object> ordering = new JooqPageOrdering<>(LEDGER);
        final CursorPageRequest request = (CursorPageRequest) PageRequest.beforeCursor(BOUNDARY, 1, SIZE, false);

        // Act
        final String sql = DSL_CONTEXT.renderInlined(ordering.seekCondition(request, Order.by(Sort.asc(CODE))));

        // Assert
        assertThat(sql).isEqualTo("(ledger.code < 'b' or (ledger.code = 'b' and ledger.id < 'x'))");
    }

    @Test
    @DisplayName("A first page seeks nothing")
    void shouldSeekNothingWhenRequestCarriesNoCursor() {

        // Arrange
        final JooqPageOrdering<Object> ordering = new JooqPageOrdering<>(LEDGER);
        final CursorPageRequest request = (CursorPageRequest) PageRequest.initialCursor(SIZE, false);

        // Act / Assert
        assertThat(DSL_CONTEXT.render(ordering.seekCondition(request, Order.by(Sort.asc(CODE)))))
            .isEqualTo(DSL_CONTEXT.render(DSL.noCondition()));
    }
}
