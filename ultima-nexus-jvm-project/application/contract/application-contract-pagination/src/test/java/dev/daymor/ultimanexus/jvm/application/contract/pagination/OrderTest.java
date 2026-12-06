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

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link Order} composition and iteration.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class OrderTest {

    /** Primary sort property used throughout these tests. */
    private static final String NAME = "name";

    /** Secondary sort property used throughout these tests. */
    private static final String CREATED_AT = "createdAt";

    @Test
    void shouldReturnEmptyOrderWhenUnsortedFactoryCalled() {

        final Order<Object> order = Order.unsorted();

        assertThat(order.sorts()).isEmpty();
        assertThat(order.isUnsorted()).isTrue();
        assertThat(order.isSorted()).isFalse();
    }

    @Test
    void shouldComposeSortsInPrecedenceOrderWhenByVarargsCalled() {

        final Sort<Object> primary = Sort.asc(NAME);
        final Sort<Object> secondary = Sort.desc(CREATED_AT);

        final Order<Object> order = Order.by(primary, secondary);

        assertThat(order.sorts()).containsExactly(primary, secondary);
        assertThat(order.isSorted()).isTrue();
    }

    @Test
    void shouldComposeSortsInPrecedenceOrderWhenByListCalled() {

        final Sort<Object> primary = Sort.asc(NAME);
        final Sort<Object> secondary = Sort.desc(CREATED_AT);

        final Order<Object> order = Order.by(List.of(primary, secondary));

        assertThat(order.sorts()).containsExactly(primary, secondary);
    }

    @Test
    void shouldIterateSortsInPrecedenceOrder() {

        final Sort<Object> primary = Sort.asc(NAME);
        final Sort<Object> secondary = Sort.desc(CREATED_AT);
        final Order<Object> order = Order.by(primary, secondary);

        assertThat(order).containsExactly(primary, secondary);
    }

    @Test
    void shouldReturnImmutableSortsListWhenBuildingOrder() {

        final Order<Object> order = Order.by(Sort.asc(NAME));

        assertThat(order.sorts()).isUnmodifiable();
    }

    @Test
    void shouldPreserveDirectivesWhenCastToAnotherTargetType() {

        final Order<String> order = Order.by(Sort.asc(NAME), Sort.desc(CREATED_AT));

        final Order<Integer> cast = order.cast();

        assertThat(cast.sorts()).extracting(Sort::property).containsExactly(NAME, CREATED_AT);
        assertThat(cast.sorts()).extracting(Sort::direction).containsExactly(Direction.ASC, Direction.DESC);
    }
}
