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

package dev.daymor.ultimanexus.jvm.annotation;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link Operator} and {@link Operator.Arity}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class OperatorTest {

    /** Two values for binary-arity tests. */
    private static final int BINARY_VALUE_COUNT = 2;

    /** Five values for variadic-arity tests. */
    private static final int VARIADIC_VALUE_COUNT = 5;

    @Test
    void shouldDeclareUnaryArityForEqualityOperators() {

        assertThat(Operator.EQ.arity()).isEqualTo(Operator.Arity.UNARY);
        assertThat(Operator.NEQ.arity()).isEqualTo(Operator.Arity.UNARY);
    }

    @Test
    void shouldDeclareBinaryArityForBetweenOperator() {

        assertThat(Operator.BETWEEN.arity()).isEqualTo(Operator.Arity.BINARY);
    }

    @Test
    void shouldDeclareVariadicArityForInOperator() {

        assertThat(Operator.IN.arity()).isEqualTo(Operator.Arity.VARIADIC);
    }

    @Test
    void shouldDeclareNullaryArityForNullChecks() {

        assertThat(Operator.IS_NULL.arity()).isEqualTo(Operator.Arity.NULLARY);
        assertThat(Operator.IS_NOT_NULL.arity()).isEqualTo(Operator.Arity.NULLARY);
    }

    @Test
    void shouldAcceptZeroValuesForNullaryArity() {

        assertThat(Operator.Arity.NULLARY.acceptsValues(0)).isTrue();
        assertThat(Operator.Arity.NULLARY.acceptsValues(1)).isFalse();
    }

    @Test
    void shouldAcceptOneValueForUnaryArity() {

        assertThat(Operator.Arity.UNARY.acceptsValues(1)).isTrue();
        assertThat(Operator.Arity.UNARY.acceptsValues(0)).isFalse();
        assertThat(Operator.Arity.UNARY.acceptsValues(BINARY_VALUE_COUNT)).isFalse();
    }

    @Test
    void shouldAcceptExactlyTwoValuesForBinaryArity() {

        assertThat(Operator.Arity.BINARY.acceptsValues(BINARY_VALUE_COUNT)).isTrue();
        assertThat(Operator.Arity.BINARY.acceptsValues(1)).isFalse();
        assertThat(Operator.Arity.BINARY.acceptsValues(VARIADIC_VALUE_COUNT)).isFalse();
    }

    @Test
    void shouldAcceptOneOrMoreValuesForVariadicArity() {

        assertThat(Operator.Arity.VARIADIC.acceptsValues(1)).isTrue();
        assertThat(Operator.Arity.VARIADIC.acceptsValues(VARIADIC_VALUE_COUNT)).isTrue();
        assertThat(Operator.Arity.VARIADIC.acceptsValues(0)).isFalse();
    }
}
