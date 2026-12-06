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

package dev.daymor.ultimanexus.jvm.application.contract.bulk;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link FilteredWriteBounds} factories and the
 * {@code limit}/{@code orderBy} coupling invariant.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FilteredWriteBoundsTest {

    /** Sample row bound. */
    private static final int ROW_BOUND = 100;

    /** Sample ordering attribute. */
    private static final String ORDER_BY = "createdAt";

    /** Substring expected in the {@code limit}/{@code orderBy} coupling-violation message. */
    private static final String ORDER_BY_FRAGMENT = "orderBy";

    @Test
    void shouldExposeEmptyBounds() {

        final FilteredWriteBounds bounds = FilteredWriteBounds.none();

        assertThat(bounds.dryRun()).isFalse();
        assertThat(bounds.limit()).isNull();
        assertThat(bounds.orderBy()).isNull();
        assertThat(bounds.missingAsDefault()).isFalse();
        assertThat(bounds.isBounded()).isFalse();
    }

    @Test
    void shouldExposeDryRunOnlyBounds() {

        final FilteredWriteBounds bounds = FilteredWriteBounds.dryRunOnly();

        assertThat(bounds.dryRun()).isTrue();
        assertThat(bounds.isBounded()).isFalse();
    }

    @Test
    void shouldExposeBoundedWriteBounds() {

        final FilteredWriteBounds bounds = FilteredWriteBounds.bounded(ROW_BOUND, ORDER_BY);

        assertThat(bounds.dryRun()).isFalse();
        assertThat(bounds.limit()).isEqualTo(ROW_BOUND);
        assertThat(bounds.orderBy()).isEqualTo(ORDER_BY);
        assertThat(bounds.isBounded()).isTrue();
    }

    @Test
    void shouldRejectNonPositiveLimit() {

        assertThatThrownBy(() -> new FilteredWriteBounds(false, 0, ORDER_BY, false))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("limit");
    }

    @Test
    void shouldRejectLimitWithoutOrderBy() {

        assertThatThrownBy(() -> new FilteredWriteBounds(false, ROW_BOUND, null, false))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining(ORDER_BY_FRAGMENT);
    }

    @Test
    void shouldRejectOrderByWithoutLimit() {

        assertThatThrownBy(() -> new FilteredWriteBounds(false, null, ORDER_BY, false))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining(ORDER_BY_FRAGMENT);
    }
}
