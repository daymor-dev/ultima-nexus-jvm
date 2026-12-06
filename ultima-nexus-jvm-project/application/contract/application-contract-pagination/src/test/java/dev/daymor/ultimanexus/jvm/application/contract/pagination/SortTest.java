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

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link Sort} factory methods and validation.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SortTest {

    /** Property name used throughout these tests. */
    private static final String PROPERTY = "name";

    /** Token used in exception-message assertions. */
    private static final String PROPERTY_TOKEN = "property";

    @Test
    void shouldReturnAscendingSortWhenAscFactoryCalled() {

        final Sort<Object> sort = Sort.asc(PROPERTY);

        assertThat(sort.property()).isEqualTo(PROPERTY);
        assertThat(sort.direction()).isEqualTo(Direction.ASC);
        assertThat(sort.ignoreCase()).isFalse();
        assertThat(sort.isAscending()).isTrue();
        assertThat(sort.isDescending()).isFalse();
    }

    @Test
    void shouldReturnDescendingSortWhenDescFactoryCalled() {

        final Sort<Object> sort = Sort.desc(PROPERTY);

        assertThat(sort.direction()).isEqualTo(Direction.DESC);
        assertThat(sort.isDescending()).isTrue();
    }

    @Test
    void shouldRequestCaseInsensitiveOrderingWhenAscIgnoreCaseCalled() {

        final Sort<Object> sort = Sort.ascIgnoreCase(PROPERTY);

        assertThat(sort.ignoreCase()).isTrue();
        assertThat(sort.direction()).isEqualTo(Direction.ASC);
    }

    @Test
    void shouldRequestCaseInsensitiveOrderingWhenDescIgnoreCaseCalled() {

        final Sort<Object> sort = Sort.descIgnoreCase(PROPERTY);

        assertThat(sort.ignoreCase()).isTrue();
        assertThat(sort.direction()).isEqualTo(Direction.DESC);
    }

    @Test
    void shouldBuildSortWhenOfFactoryCalledWithExplicitArgs() {

        final Sort<Object> sort = Sort.of(PROPERTY, Direction.DESC, true);

        assertThat(sort.property()).isEqualTo(PROPERTY);
        assertThat(sort.direction()).isEqualTo(Direction.DESC);
        assertThat(sort.ignoreCase()).isTrue();
    }

    @Test
    void shouldThrowExceptionWhenPropertyIsBlank() {

        assertThatThrownBy(() -> Sort.asc("  ")).isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining(PROPERTY_TOKEN);
    }

    @Test
    void shouldThrowExceptionWhenPropertyIsEmpty() {

        assertThatThrownBy(() -> Sort.asc("")).isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining(PROPERTY_TOKEN);
    }
}
