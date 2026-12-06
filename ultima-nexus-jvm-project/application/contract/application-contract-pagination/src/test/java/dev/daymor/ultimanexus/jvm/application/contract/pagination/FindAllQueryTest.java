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

package dev.daymor.ultimanexus.jvm.application.contract.pagination;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link FindAllQuery} construction and the phantom
 * target-type {@link FindAllQuery#cast()} reinterpretation used by
 * the persistence-adapter layer boundary.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FindAllQueryTest {

    /** Sample sort property used throughout these tests. */
    private static final String NAME = "name";

    /** Sample page size used throughout these tests. */
    private static final int PAGE_SIZE = 20;

    @Test
    void shouldDefaultFetchPlanToEmptyWhenOfFactoryCalled() {

        final FindAllQuery<String> query = FindAllQuery.of(PageRequest.ofSize(PAGE_SIZE), Order.by(Sort.asc(NAME)));

        assertThat(query.fetchPlan()).isEqualTo(FetchPlan.empty());
        assertThat(query.order().sorts()).extracting(Sort::property).containsExactly(NAME);
    }

    @Test
    void shouldPreserveRequestOrderAndFetchPlanWhenCastToAnotherTargetType() {

        final PageRequest request = PageRequest.ofSize(PAGE_SIZE);
        final FetchPlan fetchPlan = FetchPlan.of("address");
        final FindAllQuery<String> query = new FindAllQuery<>(request, Order.by(Sort.desc(NAME)), fetchPlan);

        final FindAllQuery<Integer> cast = query.cast();

        assertThat(cast.request()).isSameAs(request);
        assertThat(cast.fetchPlan()).isSameAs(fetchPlan);
        assertThat(cast.order().sorts()).extracting(Sort::property).containsExactly(NAME);
        assertThat(cast.order().sorts()).extracting(Sort::direction).containsExactly(Direction.DESC);
    }
}
