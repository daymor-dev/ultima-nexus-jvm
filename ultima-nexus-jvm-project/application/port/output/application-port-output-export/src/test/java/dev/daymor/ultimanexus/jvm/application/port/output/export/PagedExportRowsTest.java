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

package dev.daymor.ultimanexus.jvm.application.port.output.export;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.pagination.FetchPlan;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.OffsetPageRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Order;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Page;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.PageRequest;
import dev.daymor.ultimanexus.jvm.application.port.output.pagination.OutputPortFindAll;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link PagedExportRows}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class PagedExportRowsTest {

    /** The number of rows each fetched page carries. */
    private static final int PAGE_SIZE = 2;

    /** The number of page fetches a five-row, two-per-page walk performs. */
    private static final int EXPECTED_PAGE_FETCHES = 3;

    /** The row ceiling the bounded-export fixtures configure. */
    private static final int CEILING = 3;

    /** The only property the showcase rows expose. */
    private static final String NAME_PROPERTY = "name";

    /** The message a page without totals reports. */
    private static final String NO_TOTALS = "This page carries no totals.";

    private static FindAllQuery<Row> firstPageQuery() {

        return new FindAllQuery<>(new OffsetPageRequest(PageRequest.FIRST_PAGE, PAGE_SIZE, false), Order.unsorted(),
            FetchPlan.empty());
    }

    private static List<String> namesOf(final PagedExportRows<UUID, Row> rows) {

        final List<String> names = new ArrayList<>();

        for (final ExportRow row: rows) {

            names.add(String.valueOf(row.value(NAME_PROPERTY)));
        }
        return names;
    }

    @Test
    void shouldWalkEveryPageWhenResultSetSpansSeveralPages() {

        // Arrange
        final FakeSource source = new FakeSource(rowsNamed("a", "b", "c", "d", "e"));
        final PagedExportRows<UUID, Row> rows = new PagedExportRows<>(source, firstPageQuery(), Row::asExportRow);

        // Act
        final List<String> names = namesOf(rows);

        // Assert
        assertThat(names).containsExactly("a", "b", "c", "d", "e");
    }

    @Test
    void shouldStopAtTheRowCeilingWhenOneIsConfigured() {

        // Arrange
        final FakeSource source = new FakeSource(rowsNamed("a", "b", "c", "d", "e"));
        final PagedExportRows<UUID, Row> rows
            = new PagedExportRows<>(source, firstPageQuery(), Row::asExportRow, CEILING);

        // Act
        final List<String> names = namesOf(rows);

        // Assert
        assertThat(names).containsExactly("a", "b", "c");
    }

    @Test
    void shouldLeaveRemainingPagesUnfetchedWhenTheCeilingIsReached() {

        // Arrange
        final FakeSource source = new FakeSource(rowsNamed("a", "b", "c", "d", "e"));
        final PagedExportRows<UUID, Row> rows
            = new PagedExportRows<>(source, firstPageQuery(), Row::asExportRow, CEILING);

        // Act
        namesOf(rows);

        // Assert
        assertThat(source.queryCount()).as("the ceiling bounds the work asked of the database").isEqualTo(2);
    }

    @Test
    void shouldWalkToTheEndWhenTheCeilingIsNotPositive() {

        // Arrange
        final FakeSource source = new FakeSource(rowsNamed("a", "b", "c", "d", "e"));
        final PagedExportRows<UUID, Row> rows = new PagedExportRows<>(source, firstPageQuery(), Row::asExportRow, -1);

        // Act
        final List<String> names = namesOf(rows);

        // Assert
        assertThat(names).containsExactly("a", "b", "c", "d", "e");
    }

    @Test
    void shouldExhaustTheIteratorAtTheRowCeiling() {

        // Arrange
        final FakeSource source = new FakeSource(rowsNamed("a", "b", "c", "d", "e"));
        final Iterator<ExportRow> iterator
            = new PagedExportRows<>(source, firstPageQuery(), Row::asExportRow, CEILING).iterator();

        // Act
        for (int i = 0; i < CEILING; i++) {

            iterator.next();
        }

        // Assert
        assertThat(iterator.hasNext()).isFalse();
        assertThatThrownBy(iterator::next).isInstanceOf(NoSuchElementException.class);
    }

    @Test
    void shouldIssueOneQueryPerPageWhenWalkingResultSet() {

        // Arrange
        final FakeSource source = new FakeSource(rowsNamed("a", "b", "c", "d", "e"));
        final PagedExportRows<UUID, Row> rows = new PagedExportRows<>(source, firstPageQuery(), Row::asExportRow);

        // Act
        namesOf(rows);

        // Assert
        assertThat(source.queryCount()).isEqualTo(EXPECTED_PAGE_FETCHES);
    }

    @Test
    void shouldReturnNoRowsWhenResultSetIsEmpty() {

        // Arrange
        final FakeSource source = new FakeSource(List.of());
        final PagedExportRows<UUID, Row> rows = new PagedExportRows<>(source, firstPageQuery(), Row::asExportRow);

        // Act
        final List<String> names = namesOf(rows);

        // Assert
        assertThat(names).isEmpty();
    }

    @Test
    void shouldNotFetchAnyPageWhenIteratorIsNeverAdvanced() {

        // Arrange
        final FakeSource source = new FakeSource(rowsNamed("a", "b"));
        final PagedExportRows<UUID, Row> rows = new PagedExportRows<>(source, firstPageQuery(), Row::asExportRow);

        // Act
        final Iterator<ExportRow> iterator = rows.iterator();

        // Assert
        assertThat(iterator).isNotNull();
        assertThat(source.queryCount()).isZero();
    }

    @Test
    void shouldRejectNextWhenIteratorIsExhausted() {

        // Arrange
        final FakeSource source = new FakeSource(List.of());
        final PagedExportRows<UUID, Row> rows = new PagedExportRows<>(source, firstPageQuery(), Row::asExportRow);
        final Iterator<ExportRow> iterator = rows.iterator();

        // Act + Assert
        assertThatThrownBy(iterator::next).isInstanceOf(NoSuchElementException.class);
    }

    private static List<Row> rowsNamed(final String... names) {

        final List<Row> rows = new ArrayList<>(names.length);

        for (final String name: names) {

            rows.add(new Row(UUID.randomUUID(), name));
        }
        return rows;
    }

    private record Row(UUID id, String name) implements Identifiable<UUID> {

        @Override
        public UUID getId() {

            return id;
        }

        @Override
        public int compareTo(final Identifiable<UUID> other) {

            return id.compareTo(other.getId());
        }

        ExportRow asExportRow() {

            return property -> {

                if (NAME_PROPERTY.equals(property)) {

                    return name;
                }
                return null;
            };
        }
    }

    private static final class FakeSource implements OutputPortFindAll<UUID, Row> {

        /** Every row the source can return. */
        private final List<Row> all;

        /** The number of page fetches performed so far. */
        private final AtomicInteger queries = new AtomicInteger();

        FakeSource(final List<Row> rows) {

            this.all = List.copyOf(rows);
        }

        int queryCount() {

            return queries.get();
        }

        @Override
        public Page<Row> findAll(final FindAllQuery<Row> query) {

            queries.incrementAndGet();

            final OffsetPageRequest request = (OffsetPageRequest) query.request();
            final int from = (int) Math.min((request.page() - PageRequest.FIRST_PAGE) * request.size(), all.size());
            final int to = Math.min(from + request.size(), all.size());

            return new SlicePage(all.subList(from, to), request, to < all.size());
        }
    }

    private record SlicePage(List<Row> content, OffsetPageRequest request, boolean hasNext) implements Page<Row> {

        @Override
        public <R> Page<R> map(final Function<? super Row, ? extends R> mapper) {

            throw new UnsupportedOperationException("Not used by the export walk.");
        }

        @Override
        public boolean hasPrevious() {

            return request.page() > PageRequest.FIRST_PAGE;
        }

        @Override
        public PageRequest pageRequest() {

            return request;
        }

        @Override
        public PageRequest nextPageRequest() {

            return new OffsetPageRequest(request.page() + 1, request.size(), request.requestTotal());
        }

        @Override
        public PageRequest previousPageRequest() {

            return new OffsetPageRequest(Math.max(PageRequest.FIRST_PAGE, request.page() - 1), request.size(),
                request.requestTotal());
        }

        @Override
        public boolean hasTotals() {

            return false;
        }

        @Override
        public long totalElements() {

            throw new IllegalStateException(NO_TOTALS);
        }

        @Override
        public long totalPages() {

            throw new IllegalStateException(NO_TOTALS);
        }

        @Override
        public @Nullable Iterator<Row> iterator() {

            return content.iterator();
        }
    }
}
