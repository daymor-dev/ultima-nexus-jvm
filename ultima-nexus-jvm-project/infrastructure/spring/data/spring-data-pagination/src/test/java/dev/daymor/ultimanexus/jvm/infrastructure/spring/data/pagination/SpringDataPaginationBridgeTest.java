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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.data.pagination;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.KeysetScrollPosition;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.ScrollPosition;
import org.springframework.data.domain.Window;

import dev.daymor.ultimanexus.jvm.application.contract.pagination.CursorPageRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.CursoredPage;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Order;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Page;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.PageRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Sort;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for cursor-mode translation in
 * {@link SpringDataPaginationBridge}, covering the Spring Data
 * {@code KeysetScrollPosition} ↔ {@link Window} round-trip.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SpringDataPaginationBridgeTest {

    /** Page size used throughout these tests. */
    private static final int SIZE = 5;

    /** Property name of the primary cursor key. */
    private static final String NAME_PROPERTY = "name";

    /** Property name of the tiebreaker cursor key. */
    private static final String ID_PROPERTY = "id";

    /** Sample first key value. */
    private static final String NAME_VALUE = "Alice";

    /** Sample tiebreaker. */
    private static final long ID_VALUE = 42L;

    /** Sample first row content. */
    private static final String ROW_A = "row-a";

    /** Sample second row content. */
    private static final String ROW_B = "row-b";

    private static PageRequest.Cursor sampleCursor() {

        return PageRequest.Cursor.forKeyset(Map.of(NAME_PROPERTY, NAME_VALUE, ID_PROPERTY, ID_VALUE));
    }

    @Nested
    class ToScrollPosition {

        @Test
        void shouldReturnInitialKeysetWhenCursorAbsent() {

            final CursorPageRequest request
                = (CursorPageRequest) PageRequest.afterCursor(sampleCursor(), 1L, SIZE, false);

            final KeysetScrollPosition position = SpringDataPaginationBridge.toScrollPosition(request);

            assertThat(position.scrollsForward()).isTrue();
            assertThat(position.getKeys()).containsEntry(NAME_PROPERTY, NAME_VALUE)
                .containsEntry(ID_PROPERTY, ID_VALUE);
        }

        @Test
        void shouldReturnForwardWhenAfterCursor() {

            final CursorPageRequest request
                = (CursorPageRequest) PageRequest.afterCursor(sampleCursor(), 1L, SIZE, true);

            final KeysetScrollPosition position = SpringDataPaginationBridge.toScrollPosition(request);

            assertThat(position.scrollsForward()).isTrue();
        }

        @Test
        void shouldReturnBackwardWhenBeforeCursor() {

            final CursorPageRequest request
                = (CursorPageRequest) PageRequest.beforeCursor(sampleCursor(), 1L, SIZE, true);

            final KeysetScrollPosition position = SpringDataPaginationBridge.toScrollPosition(request);

            assertThat(position.scrollsBackward()).isTrue();
        }
    }

    @Nested
    class ToLimit {

        @Test
        void shouldEmitLimitMatchingRequestSize() {

            final PageRequest request = PageRequest.afterCursor(sampleCursor(), 1L, SIZE, true);

            final Limit limit = SpringDataPaginationBridge.toLimit(request);

            assertThat(limit.max()).isEqualTo(SIZE);
        }
    }

    @Nested
    class ToPageable {

        @Test
        void shouldRejectCursorRequest() {

            final PageRequest cursorRequest = PageRequest.afterCursor(sampleCursor(), 1L, SIZE, true);

            assertThatThrownBy(() -> SpringDataPaginationBridge.toPageable(cursorRequest, Order.unsorted()))
                .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    class FromWindow {

        @Test
        void shouldBuildCursorPageWithPerRowCursors() {

            final CursorPageRequest request = (CursorPageRequest) PageRequest
                .afterCursor(PageRequest.Cursor.forKeyset(Map.of(NAME_PROPERTY, "Anchor")), 1L, SIZE, false);
            final List<String> rows = List.of(ROW_A, ROW_B);
            final List<Map<String, Object>> rowKeysets
                = List.of(Map.of(NAME_PROPERTY, ROW_A, ID_PROPERTY, 1L), Map.of(NAME_PROPERTY, ROW_B, ID_PROPERTY, 2L));
            final Window<String> window
                = Window.from(rows, index -> ScrollPosition.forward(rowKeysets.get(index)), false);

            final Page<String> framework = SpringDataPaginationBridge.fromWindow(window, request);

            assertThat(framework.content()).containsExactlyElementsOf(rows);
            assertThat(framework).isInstanceOf(CursoredPage.class);
            final CursoredPage<String> cursored = (CursoredPage<String>) framework;
            assertThat(cursored.cursor(0).keyset()).containsEntry(NAME_PROPERTY, ROW_A);
            assertThat(cursored.cursor(1).keyset()).containsEntry(NAME_PROPERTY, ROW_B);
        }
    }

    @Nested
    class ToSpringSort {

        @Test
        void shouldKeepTheDottedPathOfRelatedColumnSoSpringDataJoinsToIt() {

            final Order<Object> order = Order.by(Sort.asc("album.artist.name"), Sort.desc("title"));

            assertThat(SpringDataPaginationBridge.toSpringSort(order)
                .stream()
                .map(entry -> entry.getProperty() + ' ' + entry.getDirection())
                .toList()).containsExactly("album.artist.name ASC", "title DESC");
        }
    }
}
