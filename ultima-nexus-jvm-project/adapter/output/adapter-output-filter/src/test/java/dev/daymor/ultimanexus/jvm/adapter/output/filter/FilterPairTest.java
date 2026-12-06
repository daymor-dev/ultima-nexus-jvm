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

package dev.daymor.ultimanexus.jvm.adapter.output.filter;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Order;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.PageRequest;
import dev.daymor.ultimanexus.jvm.domain.identifiable.testing.TestIdentifiable;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

/**
 * Unit tests for the package-private {@link FilterPair} carrier record
 * that threads a {@link FilterRequest} and {@link FindAllQuery} pair
 * through the predicate-driven read pipeline.
 *
 * <p>
 * Would regress if the canonical constructor ever stopped enforcing
 * non-null components — downstream adapter stages dereference both
 * components without re-checking.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FilterPairTest {

    /** Default page size for the find-all query used in these tests. */
    private static final int PAGE_SIZE = 20;

    @Test
    void shouldThrowNullPointerExceptionWhenFilterIsNull() {

        final FindAllQuery<TestIdentifiable<Integer>> query
            = FindAllQuery.of(PageRequest.ofSize(PAGE_SIZE), Order.unsorted());

        assertThatNullPointerException().isThrownBy(() -> new FilterPair<>(null, query)).withMessage("filter");
    }

    @Test
    void shouldThrowNullPointerExceptionWhenQueryIsNull() {

        final FilterRequest filter = FilterRequest.empty();

        assertThatNullPointerException().isThrownBy(() -> new FilterPair<>(filter, nullQuery())).withMessage("query");
    }

    @Test
    void shouldExposeFilterAndQueryComponentsWhenConstructionSucceeds() {

        final FilterRequest filter = FilterRequest.empty();
        final FindAllQuery<TestIdentifiable<Integer>> query
            = FindAllQuery.of(PageRequest.ofSize(PAGE_SIZE), Order.unsorted());

        final FilterPair<TestIdentifiable<Integer>> pair = new FilterPair<>(filter, query);

        assertThat(pair.filter()).isSameAs(filter);
        assertThat(pair.query()).isSameAs(query);
    }

    @SuppressWarnings({
        "ReturnOfNull", "NullAway"
    })
    private static FindAllQuery<TestIdentifiable<Integer>> nullQuery() {

        return null;
    }
}
