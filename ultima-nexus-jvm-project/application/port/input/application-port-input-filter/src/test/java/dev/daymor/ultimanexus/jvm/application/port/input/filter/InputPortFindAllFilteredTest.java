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

package dev.daymor.ultimanexus.jvm.application.port.input.filter;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.Operator;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterCriterion;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.OffsetPage;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Order;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Page;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.PageRequest;
import dev.daymor.ultimanexus.jvm.application.port.output.filter.OutputPortFindAllFiltered;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the default methods of
 * {@link InputPortFindAllFiltered}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class InputPortFindAllFilteredTest {

    /** Page size used throughout these tests. */
    private static final int PAGE_SIZE = 10;

    /** Sample property name used for filter criteria. */
    private static final String NAME_PROPERTY = "name";

    /** Sample value used by the filter criterion. */
    private static final String NAME_VALUE = "Acme";

    @Test
    void shouldDelegateFilteredCallToOutputPort() {

        final FilterRequest filter = FilterRequest.of(FilterCriterion.of(NAME_PROPERTY, Operator.EQ, NAME_VALUE));
        final FindAllQuery<TestModel> query = FindAllQuery.of(PageRequest.ofSize(PAGE_SIZE), Order.unsorted());
        final TestModel row = new TestModel(UUID.randomUUID());
        final Page<TestModel> expected = OffsetPage.of(List.of(row), query.request());
        final AtomicReference<FilterRequest> capturedFilter = new AtomicReference<>();
        final AtomicReference<FindAllQuery<TestModel>> capturedQuery = new AtomicReference<>();
        final InputPortFindAllFiltered<UUID, TestModel> port = capturingPort((f, q) -> {

            capturedFilter.set(f);
            capturedQuery.set(q);
            return expected;
        });

        final Page<TestModel> actual = port.findAll(filter, query);

        assertThat(actual).isSameAs(expected);
        assertThat(capturedFilter.get()).isSameAs(filter);
        assertThat(capturedQuery.get()).isSameAs(query);
    }

    @Test
    void shouldRouteUnfilteredPaginatedCallThroughEmptyFilter() {

        final FindAllQuery<TestModel> query = FindAllQuery.of(PageRequest.ofSize(PAGE_SIZE), Order.unsorted());
        final TestModel row = new TestModel(UUID.randomUUID());
        final Page<TestModel> expected = OffsetPage.of(List.of(row), query.request());
        final AtomicReference<FilterRequest> capturedFilter = new AtomicReference<>();
        final InputPortFindAllFiltered<UUID, TestModel> port = capturingPort((f, q) -> {

            capturedFilter.set(f);
            return expected;
        });

        final Page<TestModel> actual = port.findAll(query);

        assertThat(actual).isSameAs(expected);
        assertThat(capturedFilter.get().isEmpty()).isTrue();
    }

    @Test
    void shouldRouteNoArgFindAllThroughEmptyFilterAndDefaultPageCap() {

        final TestModel row = new TestModel(UUID.randomUUID());
        final AtomicReference<FilterRequest> capturedFilter = new AtomicReference<>();
        final AtomicReference<FindAllQuery<TestModel>> capturedQuery = new AtomicReference<>();
        final InputPortFindAllFiltered<UUID, TestModel> port = capturingPort((f, q) -> {

            capturedFilter.set(f);
            capturedQuery.set(q);
            return OffsetPage.of(List.of(row), q.request());
        });

        final List<TestModel> actual = port.findAll();

        assertThat(actual).containsExactly(row);
        assertThat(capturedFilter.get().isEmpty()).isTrue();
        assertThat(capturedQuery.get().request().page()).isEqualTo(PageRequest.FIRST_PAGE);
    }

    private static InputPortFindAllFiltered<UUID, TestModel> capturingPort(
        final OutputPortFindAllFiltered<UUID, TestModel> output) {

        return () -> output;
    }

    /**
     * Minimal identifiable test model.
     *
     * @param id The UUID identifier.
     */
    private record TestModel(UUID id) implements Identifiable<UUID> {

        /** Serialization version identifier. */
        @java.io.Serial
        private static final long serialVersionUID = 1L;

        @Override
        public @Nullable UUID getId() {

            return id;
        }

        @Override
        public int compareTo(final Identifiable<UUID> other) {

            return id.compareTo(other.getId());
        }

        @Override
        public boolean equals(final @Nullable Object other) {

            return other instanceof TestModel otherModel && id.equals(otherModel.id);
        }

        @Override
        public int hashCode() {

            return id.hashCode();
        }
    }
}
