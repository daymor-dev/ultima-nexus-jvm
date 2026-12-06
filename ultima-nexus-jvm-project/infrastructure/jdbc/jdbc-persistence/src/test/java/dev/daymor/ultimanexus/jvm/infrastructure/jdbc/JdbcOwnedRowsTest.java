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
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.data.relational.core.mapping.RelationalPersistentEntity;
import org.springframework.data.relational.core.query.Query;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;

import dev.daymor.ultimanexus.jvm.annotation.Operator;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterCriterion;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;

/**
 * Unit tests for {@link JdbcOwnedRows}, and for the restriction it hands
 * {@link JdbcQueryExecutor}.
 *
 * <p>
 * Every assertion reads the whole rendered criteria rather than a substring
 * of it: an owner check that merely appears in the statement passes a
 * substring test while binding to the wrong term.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class JdbcOwnedRowsTest {

    /** The subject the scopes are resolved for. */
    private static final String ALICE = "alice";

    /** The owner property the rows are narrowed on. */
    private static final String OWNER = "owner";

    /** The filtered property of the widening filter. */
    private static final String TEXT = "text";

    /** The id the by-id lookups address. */
    private static final String ROW_ID = "row-1";

    /** The by-id criteria narrowed to the subject's own rows. */
    private static final String OWN_ROW = "(id = 'row-1') AND (owner = 'alice')";

    /** The blocking Spring Data JDBC entry point. */
    @Mock
    private JdbcAggregateOperations operations;

    /** The named-parameter operations the executor's full-text search needs. */
    @Mock
    private NamedParameterJdbcOperations jdbc;

    /** The mapping metadata the executor reads keyset values from. */
    @Mock
    private RelationalPersistentEntity<?> mappedEntity;

    /** Captures the query handed to Spring Data. */
    @Captor
    private ArgumentCaptor<Query> queryCaptor;

    @Test
    void shouldNarrowTheLookupByIdToTheScope() {

        given(operations.findOne(any(Query.class), eq(NoteRow.class))).willReturn(Optional.empty());

        rows().findById(ROW_ID, OwnershipScope.ownedOnly(ALICE));

        then(operations).should().findOne(queryCaptor.capture(), eq(NoteRow.class));
        assertThat(criteriaOf(queryCaptor.getValue())).isEqualTo(OWN_ROW);
    }

    @Test
    void shouldNarrowReferencedRowToCallersReadScopeByTargetsOwnPolicy() {

        given(operations.exists(any(Query.class), eq(NoteRow.class))).willReturn(true);

        final boolean readable = JdbcOwnedRows.readable(operations, NoteRow.class, ROW_ID,
            OwnershipScope.ownedOnly(ALICE), OwnershipPolicy.direct(OWNER, OWNER, List.of(), false, ""));

        then(operations).should().exists(queryCaptor.capture(), eq(NoteRow.class));
        assertThat(readable).isTrue();
        assertThat(criteriaOf(queryCaptor.getValue())).isEqualTo(OWN_ROW);
    }

    @Test
    void shouldNotReadReferencedRowWhenNoneIsFoundInScope() {

        given(operations.exists(any(Query.class), eq(NoteRow.class))).willReturn(false);

        final boolean readable = JdbcOwnedRows.readable(operations, NoteRow.class, ROW_ID, OwnershipScope.closed(),
            OwnershipPolicy.direct(OWNER, OWNER, List.of(), false, ""));

        assertThat(readable).isFalse();
    }

    @Test
    void shouldKeepTheSharedAlternativeInsideItsOwnGroupWhenCheckingExistence() {

        given(operations.exists(any(Query.class), eq(NoteRow.class))).willReturn(true);

        final boolean exists = rows().existsById(ROW_ID, OwnershipScope.ownedAndShared(ALICE));

        then(operations).should().exists(queryCaptor.capture(), eq(NoteRow.class));
        assertThat(exists).isTrue();
        assertThat(criteriaOf(queryCaptor.getValue()))
            .isEqualTo("(id = 'row-1') AND ((owner = 'alice' OR owner IS NULL))");
    }

    @Test
    void shouldDropTheSharedRowsFromTheWritableScopeOfReaderWithoutSharedWrite() {

        given(operations.exists(any(Query.class), eq(NoteRow.class))).willReturn(false);

        rows().existsById(ROW_ID, OwnershipScope.ownedAndShared(ALICE).writable());

        then(operations).should().exists(queryCaptor.capture(), eq(NoteRow.class));
        assertThat(criteriaOf(queryCaptor.getValue())).isEqualTo(OWN_ROW);
    }

    @Test
    void shouldMatchNoRowForClosedScope() {

        assertThat(rows().restriction(OwnershipScope.closed())).hasToString("owner IS NULL AND owner IS NOT NULL");
    }

    // The regression this guards: Criteria is a flat chain, so a restriction appended to an OR filter
    // binds to its last term only and every row matching the first comes back whoever owns it.
    @Test
    void shouldKeepTheRestrictionOutsideTheCallersDisjunctionWhenCounting() {

        given(operations.count(any(Query.class), eq(NoteRow.class))).willReturn(1L);
        final FilterRequest widened = FilterRequest.of(
            List.of(FilterCriterion.of(TEXT, Operator.EQ, "mine"), FilterCriterion.of(TEXT, Operator.EQ, "theirs")),
            true);

        executor().count(widened, rows().restriction(OwnershipScope.ownedOnly(ALICE)));

        then(operations).should().count(queryCaptor.capture(), eq(NoteRow.class));
        assertThat(criteriaOf(queryCaptor.getValue()))
            .isEqualTo("(text = 'mine' OR (text = 'theirs')) AND (owner = 'alice')");
    }

    @Test
    void shouldApplyTheRestrictionAloneWhenTheCallerAskedForNothing() {

        given(operations.count(any(Query.class), eq(NoteRow.class))).willReturn(0L);

        executor().count(FilterRequest.empty(), rows().restriction(OwnershipScope.ownedOnly(ALICE)));

        then(operations).should().count(queryCaptor.capture(), eq(NoteRow.class));
        assertThat(criteriaOf(queryCaptor.getValue())).isEqualTo("owner = 'alice'");
    }

    private JdbcOwnedRows<NoteRow> rows() {

        return new JdbcOwnedRows<>(operations, jdbc, NoteRow.class, OWNER, "");
    }

    private JdbcQueryExecutor<NoteRow> executor() {

        return new JdbcQueryExecutor<>(operations, jdbc, () -> mappedEntity, NoteRow.class);
    }

    private static String criteriaOf(final Query query) {

        return query.getCriteria().map(Object::toString).orElse("");
    }

    /** The mapped entity stand-in rows are read into. */
    static final class NoteRow {}
}
