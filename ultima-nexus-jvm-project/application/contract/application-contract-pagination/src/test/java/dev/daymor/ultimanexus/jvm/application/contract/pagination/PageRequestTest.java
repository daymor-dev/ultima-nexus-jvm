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
import java.util.Map;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link PageRequest} factories and mode
 * transitions.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class PageRequestTest {

    /** Page size used throughout these tests. */
    private static final int SIZE = 20;

    /** Page number used throughout these tests. */
    private static final long PAGE = 3L;

    private static PageRequest.Cursor cursorOf(final String name, final long id) {

        final Map<String, Object> keyset = new LinkedHashMap<>();
        keyset.put("name", name);
        keyset.put("id", id);
        return PageRequest.Cursor.forKeyset(keyset);
    }

    @Nested
    class OffsetFactories {

        @Test
        void shouldReturnFirstPageWithDefaultSizeWhenOfPageLongOnly() {

            final PageRequest req = PageRequest.ofPage(PAGE);

            assertThat(req).isInstanceOf(OffsetPageRequest.class);
            assertThat(req.page()).isEqualTo(PAGE);
            assertThat(req.size()).isEqualTo(PageRequest.DEFAULT_SIZE);
            assertThat(req.mode()).isEqualTo(PageRequest.Mode.OFFSET);
            assertThat(req.requestTotal()).isTrue();
            assertThat(req.cursor()).isEmpty();
        }

        @Test
        void shouldReturnFirstPageWhenOfSizeCalled() {

            final PageRequest req = PageRequest.ofSize(SIZE);

            assertThat(req.page()).isEqualTo(PageRequest.FIRST_PAGE);
            assertThat(req.size()).isEqualTo(SIZE);
        }

        @Test
        void shouldPopulateAllFieldsWhenOfPageWithAllArgs() {

            final PageRequest req = PageRequest.ofPage(PAGE, SIZE, false);

            assertThat(req.page()).isEqualTo(PAGE);
            assertThat(req.size()).isEqualTo(SIZE);
            assertThat(req.requestTotal()).isFalse();
        }

        @Test
        void shouldComputeOffsetWhenRequested() {

            final OffsetPageRequest req = (OffsetPageRequest) PageRequest.ofPage(PAGE, SIZE, true);

            assertThat(req.offset()).isEqualTo((PAGE - 1L) * SIZE);
            assertThat(req.zeroIndexedPage()).isEqualTo(PAGE - 1L);
        }
    }

    @Nested
    class CursorFactories {

        @Test
        void shouldReturnCursorNextWhenAfterCursorCalled() {

            final PageRequest.Cursor cursor = cursorOf("key", 1L);
            final PageRequest req = PageRequest.afterCursor(cursor, 1L, SIZE, true);

            assertThat(req).isInstanceOf(CursorPageRequest.class);
            assertThat(req.mode()).isEqualTo(PageRequest.Mode.CURSOR_NEXT);
            assertThat(req.mode().isCursor()).isTrue();
            assertThat(req.cursor()).contains(cursor);
        }

        @Test
        void shouldReturnCursorPreviousWhenBeforeCursorCalled() {

            final PageRequest.Cursor cursor = cursorOf("key", 1L);
            final PageRequest req = PageRequest.beforeCursor(cursor, 1L, SIZE, true);

            assertThat(req.mode()).isEqualTo(PageRequest.Mode.CURSOR_PREVIOUS);
            assertThat(req.cursor()).contains(cursor);
        }
    }

    @Nested
    class WithoutTotalToggle {

        @Test
        void shouldReturnNewInstanceWhenToggling() {

            final PageRequest original = PageRequest.ofPage(PAGE, SIZE, true);

            final PageRequest withoutTotal = original.withoutTotal();

            assertThat(withoutTotal.requestTotal()).isFalse();
            assertThat(withoutTotal.page()).isEqualTo(PAGE);
            assertThat(withoutTotal.size()).isEqualTo(SIZE);
        }

        @Test
        void shouldReturnSameInstanceWhenAlreadyWithoutTotal() {

            final PageRequest alreadyWithout = PageRequest.ofPage(PAGE, SIZE, false);

            assertThat(alreadyWithout.withoutTotal()).isSameAs(alreadyWithout);
        }

        @Test
        void shouldReturnSameInstanceWhenAlreadyWithTotal() {

            final PageRequest alreadyWith = PageRequest.ofPage(PAGE, SIZE, true);

            assertThat(alreadyWith.withTotal()).isSameAs(alreadyWith);
        }

        @Test
        void shouldChangeSizeWhenSizeCalled() {

            final PageRequest original = PageRequest.ofPage(PAGE, SIZE, true);

            final PageRequest resized = original.size(1);

            assertThat(resized.size()).isOne();
            assertThat(resized.page()).isEqualTo(PAGE);
        }
    }

    @Nested
    class Validation {

        @Test
        void shouldThrowExceptionWhenPageBelowOne() {

            assertThatThrownBy(() -> PageRequest.ofPage(0L)).isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        void shouldThrowExceptionWhenSizeNonPositive() {

            assertThatThrownBy(() -> PageRequest.ofSize(0)).isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        void shouldThrowExceptionWhenCursorPageRequestHasOffsetMode() {

            final PageRequest.Cursor cursor = cursorOf("key", 1L);

            assertThatThrownBy(() -> new CursorPageRequest(1L, SIZE, true, PageRequest.Mode.OFFSET, cursor))
                .isInstanceOf(IllegalArgumentException.class);
        }
    }
}
