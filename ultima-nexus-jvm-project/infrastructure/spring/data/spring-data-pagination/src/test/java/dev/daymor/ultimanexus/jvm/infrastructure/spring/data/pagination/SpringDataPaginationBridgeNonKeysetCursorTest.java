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

import org.junit.jupiter.api.Test;
import org.springframework.data.domain.ScrollPosition;
import org.springframework.data.domain.Window;

import dev.daymor.ultimanexus.jvm.application.contract.pagination.CursorPageRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.PageRequest;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit test for the non-keyset {@link ScrollPosition} guard inside
 * {@link SpringDataPaginationBridge#fromWindow}.
 *
 * <p>
 * Cursor-mode framework requests are translated to Spring Data
 * keyset queries, so the bridge expects every per-row position
 * carried by the returned {@link Window} to be a
 * {@link org.springframework.data.domain.KeysetScrollPosition}. A
 * non-keyset position — for example the offset-style position
 * produced by a misconfigured repository fragment — indicates the
 * repository did not honour the keyset request, which must surface
 * as an {@link IllegalStateException} naming the unexpected type so
 * a regression is easy to diagnose.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SpringDataPaginationBridgeNonKeysetCursorTest {

    /** Page size used by the synthetic request. */
    private static final int SIZE = 5;

    /** Anchor cursor key used by the synthetic request. */
    private static final String ANCHOR_KEY = "anchor";

    @Test
    void shouldThrowIllegalStateWhenWindowPositionIsNotKeysetScrollPosition() {

        // Arrange
        final CursorPageRequest request = (CursorPageRequest) PageRequest
            .afterCursor(PageRequest.Cursor.forKeyset(Map.of("name", ANCHOR_KEY)), 1L, SIZE, false);
        final List<String> rows = List.of("row-a");
        final Window<String> window = Window.from(rows, index -> ScrollPosition.offset(0), false);

        // Act / Assert
        assertThatThrownBy(() -> SpringDataPaginationBridge.fromWindow(window, request))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("expected KeysetScrollPosition")
            .hasMessageContaining("OffsetScrollPosition");
    }
}
