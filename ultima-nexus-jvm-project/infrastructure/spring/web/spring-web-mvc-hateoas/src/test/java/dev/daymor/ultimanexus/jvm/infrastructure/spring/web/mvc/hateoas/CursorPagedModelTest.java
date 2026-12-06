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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.hateoas;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CursorPagedModelTest {

    /** Sample row used to populate page content in test fixtures. */
    private static final String ROW_A = "row-a";

    /** Second sample row for multi-row assertions. */
    private static final String ROW_B = "row-b";

    /** Sample encoded cursor token paired with {@link #ROW_A}. */
    private static final String TOKEN_A = "token-a";

    /** Sample encoded cursor token paired with {@link #ROW_B}. */
    private static final String TOKEN_B = "token-b";

    /** Default page size used when the test does not exercise size validation. */
    private static final int DEFAULT_SIZE = 20;

    @Test
    void shouldThrowExceptionWhenContentAndCursorTokensSizesMismatch() {

        final CursorPagedModel.PageMetadata metadata
            = new CursorPagedModel.PageMetadata(DEFAULT_SIZE, null, false, false);

        assertThatThrownBy(() -> new CursorPagedModel<>(List.of(ROW_A, ROW_B), List.of(TOKEN_A), metadata))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("content size")
            .hasMessageContaining("cursorTokens size");
    }

    @Test
    void shouldRejectPageMetadataWithNonPositiveSize() {

        assertThatThrownBy(() -> new CursorPagedModel.PageMetadata(0, null, false, false))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("size must be > 0");
    }

    @Test
    void shouldRejectPageMetadataWithNegativeTotalElements() {

        assertThatThrownBy(() -> new CursorPagedModel.PageMetadata(DEFAULT_SIZE, -1L, false, false))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("totalElements must be >= 0");
    }

    @Test
    void shouldExposeTokensIndexedByPositionPreservingInsertionOrder() {

        final CursorPagedModel.PageMetadata metadata
            = new CursorPagedModel.PageMetadata(DEFAULT_SIZE, 2L, false, false);
        final CursorPagedModel<String> model
            = new CursorPagedModel<>(List.of(ROW_A, ROW_B), List.of(TOKEN_A, TOKEN_B), metadata);

        final Map<Integer, String> tokens = model.tokensByIndex();

        assertThat(tokens).containsExactly(Map.entry(0, TOKEN_A), Map.entry(1, TOKEN_B));
    }

    @Test
    void shouldReturnEmptyTokensMapWhenPageHasNoRows() {

        final CursorPagedModel.PageMetadata metadata
            = new CursorPagedModel.PageMetadata(DEFAULT_SIZE, 0L, false, false);
        final CursorPagedModel<String> model = new CursorPagedModel<>(List.of(), List.of(), metadata);

        assertThat(model.tokensByIndex()).isEmpty();
    }

    @Test
    void shouldExposeImmutableContentAndCursorTokensViews() {

        final CursorPagedModel.PageMetadata metadata
            = new CursorPagedModel.PageMetadata(DEFAULT_SIZE, null, false, false);
        final CursorPagedModel<String> model = new CursorPagedModel<>(List.of(ROW_A), List.of(TOKEN_A), metadata);

        assertThatThrownBy(() -> model.getContent().clear()).isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> model.getCursorTokens().clear()).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void shouldReflectHasNextAndHasPreviousFromUnderlyingPageMetadata() {

        final CursorPagedModel.PageMetadata metadata
            = new CursorPagedModel.PageMetadata(DEFAULT_SIZE, null, true, true);
        final CursorPagedModel<String> model = new CursorPagedModel<>(List.of(ROW_A), List.of(TOKEN_A), metadata);

        assertThat(model.hasNext()).isTrue();
        assertThat(model.hasPrevious()).isTrue();
    }
}
