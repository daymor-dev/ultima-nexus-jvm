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

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link AggregateValidation}, the wire-form validation behind every
 * generated typed aggregate record.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class AggregateValidationTest {

    /** The only aggregable field of the fixture allowlist. */
    private static final String REVENUE = "revenue";

    /** The only groupable field of the fixture allowlist. */
    private static final String STATUS = "status";

    /** The fixture aggregable allowlist. */
    private static final Set<String> AGGREGABLE = Set.of(REVENUE);

    /** The fixture groupable allowlist. */
    private static final Set<String> GROUPABLE = Set.of(STATUS);

    @Test
    void shouldParseProjectionWhenFieldIsAggregable() {

        final List<AggregateProjection> projections
            = AggregateValidation.validate(List.of("total:revenue.sum()"), AGGREGABLE);

        assertThat(projections).containsExactly(new AggregateProjection("total", REVENUE, AggregateFunction.SUM));
    }

    @Test
    void shouldRejectAsInvalidInputWhenProjectionIsMalformed() {

        assertThatThrownBy(() -> AggregateValidation.validate(List.of("revenue.sum"), AGGREGABLE))
            .isInstanceOf(InvalidInputException.class);
    }

    @Test
    void shouldRejectAsInvalidInputWhenFunctionIsOutsideAllowlist() {

        assertThatThrownBy(() -> AggregateValidation.validate(List.of("revenue.median()"), AGGREGABLE))
            .isInstanceOf(InvalidInputException.class);
    }

    @Test
    void shouldRejectAsInvalidInputWhenNumericAggregateHasNoField() {

        assertThatThrownBy(() -> AggregateValidation.validate(List.of("sum()"), AGGREGABLE))
            .isInstanceOf(InvalidInputException.class);
    }

    @Test
    void shouldRejectAsInvalidInputWhenFieldIsNotAggregable() {

        assertThatThrownBy(() -> AggregateValidation.validate(List.of("cost.sum()"), AGGREGABLE))
            .isInstanceOf(InvalidInputException.class);
    }

    @Test
    void shouldRejectAsInvalidInputWhenGroupByFieldIsNotGroupable() {

        assertThatThrownBy(() -> AggregateValidation.validateGroupBy(List.of("country"), GROUPABLE))
            .isInstanceOf(InvalidInputException.class);
    }

    @Test
    void shouldKeepGroupableFieldsWhenGroupByIsValid() {

        assertThat(AggregateValidation.validateGroupBy(List.of(" status "), GROUPABLE)).containsExactly(STATUS);
    }

    @Test
    void shouldResolveFunctionIgnoringCaseWhenWireNameIsAllowlisted() {

        assertThat(AggregateFunction.fromWireName("SUM")).isEqualTo(AggregateFunction.SUM);
    }
}
