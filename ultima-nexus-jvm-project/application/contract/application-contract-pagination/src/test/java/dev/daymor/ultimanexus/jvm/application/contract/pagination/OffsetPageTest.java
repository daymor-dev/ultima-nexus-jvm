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

import java.util.List;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link OffsetPage} navigation, totals, and
 * iteration.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class OffsetPageTest {

    /** Page size used throughout these tests. */
    private static final int PAGE_SIZE = 2;

    /** Total-elements count used throughout these tests. */
    private static final long TOTAL_ELEMENTS = 5L;

    /** Last page number given {@link #TOTAL_ELEMENTS} / {@link #PAGE_SIZE}. */
    private static final long LAST_PAGE = 3L;

    @Nested
    class WithTotals {

        @Test
        void shouldReportTotalsAndComputeTotalPages() {

            final PageRequest req = PageRequest.ofPage(1L, PAGE_SIZE, true);
            final OffsetPage<String> page = OffsetPage.of(List.of("a", "b"), req, TOTAL_ELEMENTS);

            assertThat(page.hasTotals()).isTrue();
            assertThat(page.totalElements()).isEqualTo(TOTAL_ELEMENTS);
            assertThat(page.totalPages()).isEqualTo(LAST_PAGE);
            assertThat(page.hasNext()).isTrue();
            assertThat(page.hasPrevious()).isFalse();
        }

        @Test
        void shouldHaveNoNextOnLastPage() {

            final PageRequest req = PageRequest.ofPage(LAST_PAGE, PAGE_SIZE, true);
            final OffsetPage<String> page = OffsetPage.of(List.of("e"), req, TOTAL_ELEMENTS);

            assertThat(page.hasNext()).isFalse();
            assertThat(page.hasPrevious()).isTrue();
        }

        @Test
        void shouldProvideNextPageRequestPreservingFlags() {

            final PageRequest req = PageRequest.ofPage(1L, PAGE_SIZE, true);
            final OffsetPage<String> page = OffsetPage.of(List.of("a", "b"), req, TOTAL_ELEMENTS);

            final PageRequest next = page.nextPageRequest();

            assertThat(next.page()).isEqualTo(2L);
            assertThat(next.size()).isEqualTo(PAGE_SIZE);
            assertThat(next.requestTotal()).isTrue();
        }

        @Test
        void shouldThrowWhenNextPageRequestedOnLastPage() {

            final PageRequest req = PageRequest.ofPage(LAST_PAGE, PAGE_SIZE, true);
            final OffsetPage<String> page = OffsetPage.of(List.of("e"), req, TOTAL_ELEMENTS);

            assertThatThrownBy(page::nextPageRequest).isInstanceOf(IllegalStateException.class);
        }

        @Test
        void shouldThrowWhenPreviousPageRequestedOnFirstPage() {

            final PageRequest req = PageRequest.ofPage(1L, PAGE_SIZE, true);
            final OffsetPage<String> page = OffsetPage.of(List.of("a", "b"), req, TOTAL_ELEMENTS);

            assertThatThrownBy(page::previousPageRequest).isInstanceOf(IllegalStateException.class);
        }
    }

    @Nested
    class WithoutTotals {

        @Test
        void shouldNotReportTotals() {

            final PageRequest req = PageRequest.ofPage(1L, PAGE_SIZE, false);
            final OffsetPage<String> page = OffsetPage.of(List.of("a", "b"), req);

            assertThat(page.hasTotals()).isFalse();
            assertThat(page.hasNext()).isTrue();
        }

        @Test
        void shouldThrowWhenTotalElementsCalledWithoutTotals() {

            final OffsetPage<String> page = OffsetPage.of(List.of("a"), PageRequest.ofSize(PAGE_SIZE).withoutTotal());

            assertThatThrownBy(page::totalElements).isInstanceOf(IllegalStateException.class);
        }

        @Test
        void shouldInferNoNextWhenPageNotFull() {

            final PageRequest req = PageRequest.ofSize(PAGE_SIZE).withoutTotal();
            final OffsetPage<String> page = OffsetPage.of(List.of("a"), req);

            assertThat(page.hasNext()).isFalse();
        }
    }

    @Nested
    class Iteration {

        @Test
        void shouldIterateContent() {

            final OffsetPage<String> page = OffsetPage.of(List.of("a", "b"), PageRequest.ofSize(PAGE_SIZE));

            assertThat(page).containsExactly("a", "b");
            assertThat(page.hasContent()).isTrue();
            assertThat(page.numberOfElements()).isEqualTo(PAGE_SIZE);
            assertThat(page.stream().toList()).containsExactly("a", "b");
        }

        @Test
        void shouldReportEmptyWhenNoContent() {

            final OffsetPage<String> page = OffsetPage.empty(PageRequest.ofSize(PAGE_SIZE));

            assertThat(page.hasContent()).isFalse();
            assertThat(page.numberOfElements()).isZero();
        }
    }
}
