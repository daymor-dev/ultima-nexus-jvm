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

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link CursorPage} navigation and per-row cursor
 * access.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class CursorPageTest {

    /** Page size used throughout these tests. */
    private static final int PAGE_SIZE = 2;

    /** Total-elements count used throughout these tests. */
    private static final long TOTAL_ELEMENTS = 10L;

    /** Expected total-pages given {@link #TOTAL_ELEMENTS} / {@link #PAGE_SIZE}. */
    private static final long EXPECTED_TOTAL_PAGES = 5L;

    /** First cursor anchor used in tests. */
    private static final PageRequest.Cursor ANCHOR = cursorOf("anchor", 0L);

    /** First row cursor used in tests. */
    private static final PageRequest.Cursor FIRST_ROW_CURSOR = cursorOf("a", 1L);

    /** Last row cursor used in tests. */
    private static final PageRequest.Cursor LAST_ROW_CURSOR = cursorOf("b", 2L);

    private static PageRequest.Cursor cursorOf(final String name, final long id) {

        final Map<String, Object> keyset = new LinkedHashMap<>();
        keyset.put("name", name);
        keyset.put("id", id);
        return PageRequest.Cursor.forKeyset(keyset);
    }

    private static CursorPageRequest requestWithTotal() {

        return (CursorPageRequest) PageRequest.afterCursor(ANCHOR, 1L, PAGE_SIZE, true);
    }

    private static CursorPageRequest requestWithoutTotal() {

        return (CursorPageRequest) PageRequest.afterCursor(ANCHOR, 1L, PAGE_SIZE, false);
    }

    @Nested
    class Construction {

        @Test
        void shouldBuildPageWhenContentAndCursorsAligned() {

            final CursorPage<String> page = CursorPage.of(List.of("a", "b"), List.of(FIRST_ROW_CURSOR, LAST_ROW_CURSOR),
                requestWithTotal(), TOTAL_ELEMENTS);

            assertThat(page.content()).containsExactly("a", "b");
            assertThat(page.cursor(0)).isEqualTo(FIRST_ROW_CURSOR);
            assertThat(page.cursor(1)).isEqualTo(LAST_ROW_CURSOR);
        }

        @Test
        void shouldThrowWhenContentAndCursorsSizesDiffer() {

            assertThatThrownBy(() -> CursorPage.of(List.of("a", "b"), List.of(FIRST_ROW_CURSOR), requestWithTotal()))
                .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        void shouldBuildEmptyPage() {

            final CursorPage<String> page = CursorPage.empty(requestWithTotal());

            assertThat(page.hasContent()).isFalse();
            assertThat(page.hasNext()).isFalse();
            assertThat(page.hasPrevious()).isFalse();
        }
    }

    @Nested
    class Navigation {

        @Test
        void shouldOfferNextRequestAnchoredOnLastCursor() {

            final CursorPage<String> page
                = CursorPage.of(List.of("a", "b"), List.of(FIRST_ROW_CURSOR, LAST_ROW_CURSOR), requestWithTotal());

            assertThat(page.hasNext()).isTrue();
            final PageRequest next = page.nextPageRequest();

            assertThat(next.mode()).isEqualTo(PageRequest.Mode.CURSOR_NEXT);
            assertThat(next.cursor()).contains(LAST_ROW_CURSOR);
        }

        @Test
        void shouldOfferPreviousRequestAnchoredOnFirstCursor() {

            final CursorPage<String> page
                = CursorPage.of(List.of("a", "b"), List.of(FIRST_ROW_CURSOR, LAST_ROW_CURSOR), requestWithTotal());

            assertThat(page.hasPrevious()).isTrue();
            final PageRequest prev = page.previousPageRequest();

            assertThat(prev.mode()).isEqualTo(PageRequest.Mode.CURSOR_PREVIOUS);
            assertThat(prev.cursor()).contains(FIRST_ROW_CURSOR);
        }

        @Test
        void shouldHaveNoNextWhenPageNotFull() {

            final CursorPage<String> page = CursorPage.of(List.of("a"), List.of(FIRST_ROW_CURSOR), requestWithTotal());

            assertThat(page.hasNext()).isFalse();
        }
    }

    @Nested
    class Totals {

        @Test
        void shouldReportTotalsWhenRequested() {

            final CursorPage<String> page = CursorPage.of(List.of("a", "b"), List.of(FIRST_ROW_CURSOR, LAST_ROW_CURSOR),
                requestWithTotal(), TOTAL_ELEMENTS);

            assertThat(page.hasTotals()).isTrue();
            assertThat(page.totalElements()).isEqualTo(TOTAL_ELEMENTS);
            assertThat(page.totalPages()).isEqualTo(EXPECTED_TOTAL_PAGES);
        }

        @Test
        void shouldThrowWhenTotalElementsCalledWithoutTotals() {

            final CursorPage<String> page
                = CursorPage.of(List.of("a", "b"), List.of(FIRST_ROW_CURSOR, LAST_ROW_CURSOR), requestWithoutTotal());

            assertThat(page.hasTotals()).isFalse();
            assertThatThrownBy(page::totalElements).isInstanceOf(IllegalStateException.class);
        }
    }
}
