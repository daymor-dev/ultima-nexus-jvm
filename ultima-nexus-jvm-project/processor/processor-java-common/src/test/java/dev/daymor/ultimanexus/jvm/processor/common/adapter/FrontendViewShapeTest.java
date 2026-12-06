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

package dev.daymor.ultimanexus.jvm.processor.common.adapter;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for the neutral reading of {@code @ListView} and
 * {@code @DetailView}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FrontendViewShapeTest {

    /** A field name fixture. */
    private static final String TITLE = "title";

    /** A second field name fixture. */
    private static final String STATUS = "status";

    @Test
    void shouldReadAsUnstatedWhenNothingWasDeclared() {

        assertThat(FrontendViewShape.UNSTATED.isStated()).isFalse();
    }

    @Test
    void shouldReadAsUnstatedWhenEveryMemberWasDeclaredEmpty() {

        final FrontendViewShape shape = FrontendViewShape.of(List.of(), List.of(), List.of(), 0, List.of());

        assertThat(shape.isStated()).as("declaring the annotation with no members must behave as not declaring it")
            .isFalse();
    }

    @Test
    void shouldReadAsStatedWhenAnyMemberWasDeclared() {

        final FrontendViewShape shape = FrontendViewShape.of(List.of(TITLE), List.of(), List.of(), 0, List.of());

        assertThat(shape.isStated()).isTrue();
    }

    @Test
    void shouldPreserveTheDeclaredColumnOrder() {

        final FrontendViewShape shape
            = FrontendViewShape.of(List.of(STATUS, TITLE), List.of(), List.of(), 0, List.of());

        assertThat(shape.columns()).containsExactly(STATUS, TITLE);
    }

    @Test
    void shouldIgnoreLaterSourceMutationWhenColumnsCopiedAtConstruction() {

        final List<String> source = new ArrayList<>();
        source.add(TITLE);
        final FrontendViewShape shape = FrontendViewShape.of(source, List.of(), List.of(), 0, List.of());

        source.add(STATUS);

        assertThat(shape.columns()).containsExactly(TITLE);
    }

    @Test
    void shouldRejectMutationWhenColumnsExposedToCaller() {

        final FrontendViewShape shape = FrontendViewShape.of(List.of(TITLE), List.of(), List.of(), 0, List.of());

        assertThatThrownBy(() -> shape.columns().add(STATUS)).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void shouldRejectNullColumnsWhenBuildingTheShape() {

        assertThatThrownBy(() -> FrontendViewShape.of(null, List.of(), List.of(), 0, List.of()))
            .isInstanceOf(NullPointerException.class);
    }
}
