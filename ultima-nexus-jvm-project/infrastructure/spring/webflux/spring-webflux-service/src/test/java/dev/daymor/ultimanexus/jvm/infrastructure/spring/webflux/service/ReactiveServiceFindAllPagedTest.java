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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.service;

import java.util.List;
import java.util.Map;
import java.util.concurrent.Flow;
import java.util.concurrent.atomic.AtomicInteger;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import reactor.adapter.JdkFlowAdapter;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.CursoredPage;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Order;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Page;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.PageRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Sort;
import dev.daymor.ultimanexus.jvm.application.port.output.reactive.ReactiveOutputPortFindAllFiltered;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ReactiveServiceFindAllPaged}, which assembles the page
 * envelope from the element stream and, when asked for, the count.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveServiceFindAllPagedTest {

    /** The page size every scenario requests. */
    private static final int SIZE = 10;

    /** The total the count port reports. */
    private static final long TOTAL = 42L;

    /** The sortable property the cursor keys on. */
    private static final String NAME = "name";

    /** The first row's name. */
    private static final String FIRST = "first";

    /** The second row's name. */
    private static final String SECOND = "second";

    @Test
    void shouldOmitTheTotalWhenTheRequestDidNotAskForIt() {

        // Arrange
        final CountingService service = new CountingService(null);
        final FindAllQuery<Row> query = FindAllQuery.of(PageRequest.ofPage(1, SIZE, false), Order.unsorted());

        // Act
        final Page<Row> page = pageOf(service, query);

        // Assert
        assertThat(page.hasTotals()).as("a page not asked for a total must not carry one").isFalse();
        assertThat(service.counts()).as("and must not have run the count query").isZero();
    }

    @Test
    void shouldCarryTheTotalWhenTheRequestAsksForItAndTheEntityCanCount() {

        // Arrange
        final CountingService service = new CountingService(TOTAL);
        final FindAllQuery<Row> query = FindAllQuery.of(PageRequest.ofPage(1, SIZE, true), Order.unsorted());

        // Act
        final Page<Row> page = pageOf(service, query);

        // Assert
        assertThat(page.hasTotals()).as("totals were requested").isTrue();
        assertThat(page.totalElements()).isEqualTo(TOTAL);
        assertThat(service.counts()).as("the count query ran exactly once").isEqualTo(1);
    }

    @Test
    void shouldOmitTheTotalWhenTheEntityCannotCount() {

        // Arrange — an entity that never opted into the count surface has no count port.
        final CountingService service = new CountingService(null);
        final FindAllQuery<Row> query = FindAllQuery.of(PageRequest.ofPage(1, SIZE, true), Order.unsorted());

        // Act
        final Page<Row> page = pageOf(service, query);

        // Assert
        assertThat(page.hasTotals()).as("an entity with no count port yields a page with no total").isFalse();
        assertThat(page.content()).hasSize(2);
    }

    @Test
    void shouldCarryOneCursorPerRowWhenTheRequestIsCursorMode() {

        // Arrange
        final CountingService service = new CountingService(null);
        final FindAllQuery<Row> query
            = FindAllQuery.of(PageRequest.initialCursor(SIZE, false), Order.by(List.of(Sort.asc(NAME))));

        // Act
        final Page<Row> page = pageOf(service, query);

        // Assert
        assertThat(page).as("a cursor request yields a cursored page").isInstanceOf(CursoredPage.class);
        final CursoredPage<Row> cursored = (CursoredPage<Row>) page;
        assertThat(cursored.cursor(0).keyset()).as("the cursor keys follow the sort, with the id as tiebreaker")
            .containsExactly(Map.entry(NAME, FIRST), Map.entry("id", 1));
        assertThat(cursored.cursor(1).keyset()).containsExactly(Map.entry(NAME, SECOND), Map.entry("id", 2));
    }

    private static Page<Row> pageOf(final CountingService service, final FindAllQuery<Row> query) {

        return Mono.from(JdkFlowAdapter.flowPublisherToFlux(service.findAllPage(FilterRequest.empty(), query))).block();
    }

    /**
     * A row keyed by an int id and carrying one sortable name.
     *
     * @param id   the row's identity.
     * @param name the row's sortable name.
     */
    private record Row(Integer id, String name) implements Identifiable<Integer> {

        @Override
        public Integer getId() {

            return id;
        }

        @Override
        public int compareTo(final Identifiable<Integer> other) {

            return id.compareTo(other.getId());
        }
    }

    /**
     * A paged service over two fixed rows, which counts only when a total was
     * supplied to it — standing in for an entity that did, or did not, opt
     * into the count surface.
     */
    private static final class CountingService implements ReactiveServiceFindAllPaged<Integer, Row> {

        /** The two rows every scenario pages over. */
        private static final List<Row> ROWS = List.of(new Row(1, FIRST), new Row(2, SECOND));

        /** The total to report, or {@code null} when this entity cannot count. */
        private final @Nullable Long total;

        /** How many times the count query ran. */
        private final AtomicInteger countQueries = new AtomicInteger();

        CountingService(final @Nullable Long totalOrNull) {

            this.total = totalOrNull;
        }

        int counts() {

            return countQueries.get();
        }

        @Override
        public ReactiveOutputPortFindAllFiltered<Integer, Row> getReactiveOutputPortFindAllFiltered() {

            return (filter, query) -> JdkFlowAdapter.publisherToFlowPublisher(Flux.fromIterable(ROWS));
        }

        @Override
        public Flow.@Nullable Publisher<Long> countMatching(final FilterRequest filter) {

            if (total == null) {

                return null;
            }
            return JdkFlowAdapter.publisherToFlowPublisher(Mono.fromSupplier(() -> {

                countQueries.incrementAndGet();
                return total;
            }));
        }

        @Override
        public Object keysetOf(final Row model, final String property) {

            if (NAME.equals(property)) {

                return model.name();
            }
            return model.getId();
        }
    }
}
