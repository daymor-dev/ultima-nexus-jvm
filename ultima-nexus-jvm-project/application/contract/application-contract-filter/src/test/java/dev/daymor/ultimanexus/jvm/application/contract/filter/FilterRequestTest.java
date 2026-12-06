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
import java.util.List;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.Operator;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link FilterRequest} factory methods, defensive
 * copying, and the empty-request constant.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FilterRequestTest {

    /** Property name used throughout these tests. */
    private static final String NAME = "name";

    /** Property name used to assemble the second criterion. */
    private static final String STATUS = "status";

    /** Sample value for the {@code name} criterion. */
    private static final String NAME_VALUE = "Acme";

    /** Sample value for the {@code status} criterion. */
    private static final String STATUS_VALUE = "ACTIVE";

    @Test
    void shouldReturnTheSameInstanceForEmptyRequest() {

        assertThat(FilterRequest.empty()).isSameAs(FilterRequest.empty());
        assertThat(FilterRequest.empty().isEmpty()).isTrue();
    }

    @Test
    void shouldBuildRequestFromVarargsCriteria() {

        final FilterCriterion byName = FilterCriterion.of(NAME, Operator.EQ, NAME_VALUE);
        final FilterCriterion byStatus = FilterCriterion.of(STATUS, Operator.EQ, STATUS_VALUE);

        final FilterRequest request = FilterRequest.of(byName, byStatus);

        assertThat(request.criteria()).containsExactly(byName, byStatus);
        assertThat(request.isEmpty()).isFalse();
    }

    @Test
    void shouldBuildRequestFromList() {

        final List<FilterCriterion> criteria = List.of(FilterCriterion.of(NAME, Operator.EQ, NAME_VALUE));

        final FilterRequest request = FilterRequest.of(criteria);

        assertThat(request.criteria()).isEqualTo(criteria);
    }

    @Test
    void shouldDefensivelyCopyCriteriaAtConstruction() {

        final List<FilterCriterion> mutable = new ArrayList<>();
        mutable.add(FilterCriterion.of(NAME, Operator.EQ, NAME_VALUE));

        final FilterRequest request = new FilterRequest(mutable, false);
        mutable.add(FilterCriterion.of(STATUS, Operator.EQ, STATUS_VALUE));

        assertThat(request.criteria()).hasSize(1);
    }

    @Test
    void shouldPreserveCriterionOrder() {

        final FilterCriterion first = FilterCriterion.of(NAME, Operator.EQ, NAME_VALUE);
        final FilterCriterion second = FilterCriterion.of(STATUS, Operator.EQ, STATUS_VALUE);

        final FilterRequest request = FilterRequest.of(first, second);

        assertThat(request.criteria()).containsExactly(first, second);
    }

    @Test
    void shouldDefaultToConjunctionForOfFactory() {

        final FilterRequest request = FilterRequest.of(FilterCriterion.of(NAME, Operator.EQ, NAME_VALUE));

        assertThat(request.combineWithOr()).isFalse();
    }

    @Test
    void shouldFlagDisjunctionForAnyFactory() {

        final FilterRequest request = FilterRequest.any(FilterCriterion.of(NAME, Operator.EQ, NAME_VALUE),
            FilterCriterion.of(STATUS, Operator.EQ, STATUS_VALUE));

        assertThat(request.combineWithOr()).isTrue();
        assertThat(request.criteria()).hasSize(2);
    }

    @Test
    void shouldHonourExplicitCombineWithOrFlagInTwoArgFactory() {

        final FilterRequest disjunction
            = FilterRequest.of(List.of(FilterCriterion.of(NAME, Operator.EQ, NAME_VALUE)), true);

        final FilterRequest conjunction
            = FilterRequest.of(List.of(FilterCriterion.of(NAME, Operator.EQ, NAME_VALUE)), false);

        assertThat(disjunction.combineWithOr()).isTrue();
        assertThat(conjunction.combineWithOr()).isFalse();
    }

    @Test
    void shouldConjoinTwoConjunctiveRequestsWhenAndIsCalled() {

        final FilterCriterion byName = FilterCriterion.of(NAME, Operator.EQ, NAME_VALUE);
        final FilterCriterion byStatus = FilterCriterion.of(STATUS, Operator.EQ, STATUS_VALUE);

        final FilterRequest combined = FilterRequest.of(byName).and(FilterRequest.of(byStatus));

        assertThat(combined.criteria()).containsExactly(byName, byStatus);
        assertThat(combined.combineWithOr()).isFalse();
    }

    @Test
    void shouldReturnTheOtherRequestWhenThisOneIsEmpty() {

        final FilterRequest other = FilterRequest.any(FilterCriterion.of(NAME, Operator.EQ, NAME_VALUE),
            FilterCriterion.of(STATUS, Operator.EQ, STATUS_VALUE));

        assertThat(FilterRequest.empty().and(other)).isSameAs(other);
        assertThat(other.and(FilterRequest.empty())).isSameAs(other);
    }

    @Test
    void shouldConjoinWhenTheDisjunctiveRequestHoldsOneCriterion() {

        final FilterCriterion byName = FilterCriterion.of(NAME, Operator.EQ, NAME_VALUE);
        final FilterCriterion byStatus = FilterCriterion.of(STATUS, Operator.EQ, STATUS_VALUE);

        final FilterRequest combined = FilterRequest.any(byName).and(FilterRequest.of(byStatus));

        assertThat(combined.criteria()).containsExactly(byName, byStatus);
        assertThat(combined.combineWithOr()).isFalse();
    }

    @Test
    void shouldRefuseToConjoinWhenTheRequestIsAlternativeOfSeveralCriteria() {

        final FilterRequest alternative = FilterRequest.any(FilterCriterion.of(NAME, Operator.EQ, NAME_VALUE),
            FilterCriterion.of(STATUS, Operator.EQ, STATUS_VALUE));
        final FilterRequest restriction = FilterRequest.of(FilterCriterion.of("id", Operator.IS_NULL));

        assertThatThrownBy(() -> alternative.and(restriction)).isInstanceOf(InvalidInputException.class)
            .hasMessageContaining("or");
        assertThatThrownBy(() -> restriction.and(alternative)).isInstanceOf(InvalidInputException.class);
    }
}
