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

package dev.daymor.ultimanexus.jvm.application.contract.filter.path;

import java.util.List;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for the {@link FilterPredicates} boolean combinators
 * and {@link FilterPredicate.Composite} arity validation.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FilterPredicatesTest {

    /**
     * Builds a sample leaf predicate.
     *
     * @return the leaf predicate matching {@code name = "Acme"}.
     */
    private static FilterPredicate leafA() {

        return ScalarPath.<String>of("name").eq("Acme");
    }

    /**
     * Builds a second sample leaf predicate.
     *
     * @return the leaf predicate matching {@code status = "ACTIVE"}.
     */
    private static FilterPredicate leafB() {

        return ScalarPath.<String>of("status").eq("ACTIVE");
    }

    @Test
    void shouldComposeAndOverChildren() {

        final FilterPredicate composed = FilterPredicates.and(leafA(), leafB());

        assertThat(composed).isInstanceOf(FilterPredicate.Composite.class);
        final FilterPredicate.Composite composite = (FilterPredicate.Composite) composed;
        assertThat(composite.op()).isEqualTo(FilterPredicate.BooleanOp.AND);
        assertThat(composite.children()).hasSize(2);
    }

    @Test
    void shouldComposeOrOverChildren() {

        final FilterPredicate composed = FilterPredicates.or(List.of(leafA(), leafB()));

        assertThat(composed).isInstanceOf(FilterPredicate.Composite.class);
        assertThat(((FilterPredicate.Composite) composed).op()).isEqualTo(FilterPredicate.BooleanOp.OR);
    }

    @Test
    void shouldComposeNotWithSingleChild() {

        final FilterPredicate composed = FilterPredicates.not(leafA());

        assertThat(composed).isInstanceOf(FilterPredicate.Composite.class);
        final FilterPredicate.Composite composite = (FilterPredicate.Composite) composed;
        assertThat(composite.op()).isEqualTo(FilterPredicate.BooleanOp.NOT);
        assertThat(composite.children()).hasSize(1);
    }

    @Test
    void shouldRejectEmptyAndComposite() {

        assertThatThrownBy(() -> FilterPredicates.and(List.of())).isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("at least one child");
    }

    @Test
    void shouldRejectMultiChildNotComposite() {

        assertThatThrownBy(
            () -> new FilterPredicate.Composite(FilterPredicate.BooleanOp.NOT, List.of(leafA(), leafB())))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("exactly one child");
    }

    @Test
    void shouldDefensivelyCopyChildrenList() {

        final List<FilterPredicate> source = new java.util.ArrayList<>();
        source.add(leafA());
        final FilterPredicate.Composite composite
            = new FilterPredicate.Composite(FilterPredicate.BooleanOp.AND, source);
        source.clear();
        assertThat(composite.children()).hasSize(1);
    }
}
