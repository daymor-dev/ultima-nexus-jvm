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

package dev.daymor.ultimanexus.jvm.application.contract.filter;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.Operator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link FilterCriterion} factory methods, arity
 * validation, and defensive copying.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FilterCriterionTest {

    /** Property name used throughout these tests. */
    private static final String FIELD = "name";

    /** Sample value for unary operators. */
    private static final String VALUE = "Acme";

    /** Lower bound for {@link Operator#BETWEEN} tests. */
    private static final int LOW = 1;

    /** Upper bound for {@link Operator#BETWEEN} tests. */
    private static final int HIGH = 100;

    @Test
    void shouldBuildUnaryCriterionWhenOfFactoryCalled() {

        final FilterCriterion criterion = FilterCriterion.of(FIELD, Operator.EQ, VALUE);

        assertThat(criterion.field()).isEqualTo(FIELD);
        assertThat(criterion.operator()).isEqualTo(Operator.EQ);
        assertThat(criterion.values()).containsExactly(VALUE);
    }

    @Test
    void shouldBuildBinaryCriterionWhenBetweenFactoryCalled() {

        final FilterCriterion criterion = FilterCriterion.of(FIELD, Operator.BETWEEN, LOW, HIGH);

        assertThat(criterion.values()).containsExactly(LOW, HIGH);
    }

    @Test
    void shouldBuildNullaryCriterionWhenIsNullFactoryCalled() {

        final FilterCriterion criterion = FilterCriterion.of(FIELD, Operator.IS_NULL);

        assertThat(criterion.values()).isEmpty();
    }

    @Test
    void shouldBuildVariadicCriterionWhenInFactoryCalled() {

        final List<@Nullable Object> values = List.of("A", "B", "C");

        final FilterCriterion criterion = FilterCriterion.in(FIELD, Operator.IN, values);

        assertThat(criterion.values()).hasSize(values.size()).containsExactly("A", "B", "C");
    }

    @Test
    void shouldAllowNullValueInUnaryCriterion() {

        final FilterCriterion criterion = FilterCriterion.of(FIELD, Operator.EQ, null);

        assertThat(criterion.values()).containsExactly((Object) null);
    }

    @Test
    void shouldAllowNullEntriesInVariadicCriterion() {

        final List<@Nullable Object> values = Arrays.asList("A", null, "C");

        final FilterCriterion criterion = FilterCriterion.in(FIELD, Operator.IN, values);

        assertThat(criterion.values()).containsExactly("A", null, "C");
    }

    @Test
    void shouldDefensivelyCopyValuesAtConstruction() {

        final List<@Nullable Object> mutable = new ArrayList<>();
        mutable.add("A");
        mutable.add("B");

        final FilterCriterion criterion = FilterCriterion.in(FIELD, Operator.IN, mutable);
        mutable.add("C");

        assertThat(criterion.values()).containsExactly("A", "B");
    }

    @Test
    void shouldRejectArityMismatchWhenUnaryReceivesTwoValues() {

        assertThatThrownBy(() -> new FilterCriterion(FIELD, Operator.EQ, List.of("A", "B")))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("EQ");
    }

    @Test
    void shouldRejectArityMismatchWhenNullaryReceivesValue() {

        assertThatThrownBy(() -> new FilterCriterion(FIELD, Operator.IS_NULL, List.of("A")))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("IS_NULL");
    }

    @Test
    void shouldRejectArityMismatchWhenVariadicReceivesNoValues() {

        assertThatThrownBy(() -> new FilterCriterion(FIELD, Operator.IN, List.of()))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("IN");
    }

    @Test
    void shouldRejectBlankField() {

        assertThatThrownBy(() -> FilterCriterion.of("  ", Operator.EQ, VALUE))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("field");
    }
}
