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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.data.filter;

import java.util.List;
import java.util.Map;

import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.jpa.domain.Specification;

import dev.daymor.ultimanexus.jvm.annotation.BulkSafety;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkLimits;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.FilteredWriteBounds;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;

import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;

/**
 * Unit tests for the narrowing {@link FilteredWriteRowLoader} applies for a
 * filtered write whose rows belong to a subject.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class FilteredWriteRowLoaderTest {

    /** Maximum items a bulk request may carry in these tests. */
    private static final int MAX_ITEMS = 10;

    /** Maximum rows a filtered write may affect in these tests. */
    private static final int MAX_AFFECTED = 100;

    /** Unbounded per-request bounds, so no ordering or cap is applied. */
    private static final FilteredWriteBounds UNBOUNDED
        = BulkLimits.of(MAX_ITEMS, MAX_AFFECTED, Map.of(), BulkSafety.OFF).filteredWriteBounds();

    /** The transaction-aware entity manager. */
    @Mock
    private EntityManager entityManager;

    /** The criteria builder. */
    @Mock
    private CriteriaBuilder builder;

    /** The row query. */
    @Mock
    private CriteriaQuery<SampleRow> query;

    /** The query root. */
    @Mock
    private Root<SampleRow> root;

    /** The executable query. */
    @Mock
    private TypedQuery<SampleRow> typed;

    /** The writable-scope predicate. */
    @Mock
    private Predicate scope;

    @Test
    void shouldRestrictRowsToWritableScopeWhenOneIsGiven() {

        givenQueryRuns();
        final Specification<SampleRow> writableRows = (row, rows, criteria) -> scope;

        FilteredWriteRowLoader.loadWithin(entityManager, SampleRow.class, FilterRequest.empty(), UNBOUNDED,
            writableRows);

        then(query).should().where(scope);
    }

    @Test
    void shouldLeaveUnfilteredQueryOpenWhenNoScopeIsGiven() {

        givenQueryRuns();

        FilteredWriteRowLoader.load(entityManager, SampleRow.class, FilterRequest.empty(), UNBOUNDED);

        then(query).should().from(SampleRow.class);
        then(query).should().select(root);
        then(query).shouldHaveNoMoreInteractions();
    }

    private void givenQueryRuns() {

        given(entityManager.getCriteriaBuilder()).willReturn(builder);
        given(builder.createQuery(SampleRow.class)).willReturn(query);
        given(query.from(SampleRow.class)).willReturn(root);
        given(query.select(root)).willReturn(query);
        given(entityManager.createQuery(query)).willReturn(typed);
        given(typed.getResultList()).willReturn(List.of());
    }

    /**
     * A row type standing in for a generated entity; only its class literal types
     * the query.
     *
     * @param id the row identifier.
     */
    private record SampleRow(long id) {}
}
