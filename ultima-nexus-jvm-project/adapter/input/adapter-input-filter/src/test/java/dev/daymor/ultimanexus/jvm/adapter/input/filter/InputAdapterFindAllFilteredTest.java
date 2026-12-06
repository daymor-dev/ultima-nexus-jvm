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

package dev.daymor.ultimanexus.jvm.adapter.input.filter;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.adapter.Adaptable;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.filter.TypedFilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Order;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Page;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.PageRequest;
import dev.daymor.ultimanexus.jvm.application.port.input.filter.InputPortFindAllFiltered;
import dev.daymor.ultimanexus.jvm.application.port.output.filter.OutputPortFindAllFiltered;
import dev.daymor.ultimanexus.jvm.domain.identifiable.testing.TestIdentifiable;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link InputAdapterFindAllFiltered}: the typed
 * filter record folds into a {@link FilterRequest} via the input
 * {@link Adaptable} pipeline, the supplied {@link FindAllQuery} is
 * threaded through to the wired input port, and the resulting
 * {@link Page} is routed through the output {@link Adaptable}
 * pipeline.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class InputAdapterFindAllFilteredTest {

    /** Page size used to build the find-all query. */
    private static final int PAGE_SIZE = 20;

    @Test
    void shouldFoldTypedRecordAndThreadQuery() {

        final FilterRequest folded = FilterRequest.empty();
        final TypedFilterRequest typed = () -> folded;
        final FindAllQuery<TestIdentifiable<UUID>> query
            = FindAllQuery.of(PageRequest.ofSize(PAGE_SIZE), Order.unsorted());
        final Page<TestIdentifiable<UUID>> resultPage = new EmptyPage<>(query.request());
        final AtomicReference<FilterRequest> capturedFilter = new AtomicReference<>();
        final AtomicReference<FindAllQuery<TestIdentifiable<UUID>>> capturedQuery = new AtomicReference<>();
        final OutputPortFindAllFiltered<UUID, TestIdentifiable<UUID>> outputPort = (filter, suppliedQuery) -> {

            capturedFilter.set(filter);
            capturedQuery.set(suppliedQuery);
            return resultPage;
        };
        final InputPortFindAllFiltered<UUID, TestIdentifiable<UUID>> port = () -> outputPort;
        final InputAdapterFindAllFiltered<TypedFilterRequest, UUID, TestIdentifiable<UUID>,
            Page<TestIdentifiable<UUID>>> adapter = new InputAdapterFindAllFiltered<>() {

                @Override
                public InputPortFindAllFiltered<UUID, TestIdentifiable<UUID>> getInputPortFindAllFiltered() {

                    return port;
                }

                @Override
                public
                    Adaptable<TypedFilterRequest, FilterRequest, Page<TestIdentifiable<UUID>>>
                    findAllFilteredInputAdapters() {

                    return Adaptable.from(TypedFilterRequest::toFilterRequest);
                }

                @Override
                public
                    Adaptable<Page<TestIdentifiable<UUID>>, Page<TestIdentifiable<UUID>>, Page<TestIdentifiable<UUID>>>
                    findAllFilteredOutputAdapters() {

                    return Adaptable.identity();
                }
            };

        final Page<TestIdentifiable<UUID>> out = adapter.findAllFiltered(typed, query);

        assertThat(out).isSameAs(resultPage);
        assertThat(capturedFilter.get()).isSameAs(folded);
        assertThat(capturedQuery.get()).isSameAs(query);
    }

    private record EmptyPage<T>(PageRequest pageRequest) implements Page<T> {

        /** Shared message for the unsupported navigation accessors. */
        private static final String UNSUPPORTED = "empty stub page";

        @Override
        public List<T> content() {

            return List.of();
        }

        @Override
        public boolean hasNext() {

            return false;
        }

        @Override
        public boolean hasPrevious() {

            return false;
        }

        @Override
        public PageRequest nextPageRequest() {

            throw new IllegalStateException(UNSUPPORTED);
        }

        @Override
        public PageRequest previousPageRequest() {

            throw new IllegalStateException(UNSUPPORTED);
        }

        @Override
        public boolean hasTotals() {

            return false;
        }

        @Override
        public long totalElements() {

            throw new IllegalStateException(UNSUPPORTED);
        }

        @Override
        public long totalPages() {

            throw new IllegalStateException(UNSUPPORTED);
        }

        @Override
        public <R> Page<R> map(final Function<? super T, ? extends R> mapper) {

            return new EmptyPage<>(pageRequest);
        }
    }
}
