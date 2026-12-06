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

package dev.daymor.ultimanexus.jvm.processor.java.spring;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies a child's save expression is split into what is decided once per call and what needs each row.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SaveExpressionTest {

    /** The conjunction between two checks. */
    private static final String AND = " and ";

    /** The disjunction between two checks. */
    private static final String OR = " or ";

    /** An expression naming a property like an operator. */
    private static final String OPERATOR_NAMED = "#body.and == 'x'";

    /** An expression naming a bean. */
    private static final String BEAN = "@policy.allows(authentication)";

    /** A check on the caller alone. */
    private static final String ROLE = "hasRole('EDITOR')";

    /** A check reading the child. */
    private static final String ROW = "!#body.text.startsWith('Sealed')";

    @Test
    void shouldKeepExpressionOfTheCallerAloneForTheCall() {

        final SaveExpression split = SaveExpression.split(ROLE);

        assertThat(split.callerOnly()).isEqualTo(ROLE);
        assertThat(split.perRow()).isEmpty();
    }

    @Test
    void shouldSendExpressionReadingTheChildToEachRow() {

        final SaveExpression split = SaveExpression.split(ROW);

        assertThat(split.callerOnly()).isEmpty();
        assertThat(split.perRow()).isEqualTo(ROW);
    }

    @Test
    void shouldSplitMixedExpressionAtItsTopLevelAnd() {

        final SaveExpression split = SaveExpression.split(ROLE + AND + ROW + " && authentication.name != 'x'");

        assertThat(split.callerOnly()).isEqualTo(ROLE + " and authentication.name != 'x'");
        assertThat(split.perRow()).isEqualTo(ROW);
    }

    @Test
    void shouldNotSplitInsideParenthesesOrQuotes() {

        final SaveExpression split = SaveExpression.split("(" + ROLE + AND + ROW + ") and hasAuthority('a and b')");

        assertThat(split.callerOnly()).isEqualTo("hasAuthority('a and b')");
        assertThat(split.perRow()).isEqualTo("(" + ROLE + AND + ROW + ")");
    }

    @Test
    void shouldTreatExpressionWithTopLevelOrAsOneUnit() {

        final SaveExpression split = SaveExpression.split(ROLE + OR + ROW);

        assertThat(split.callerOnly()).isEmpty();
        assertThat(split.perRow()).isEqualTo(ROLE + OR + ROW);
    }

    @Test
    void shouldNotReadPropertyNamedLikeOperatorAsOperator() {

        final SaveExpression split = SaveExpression.split(OPERATOR_NAMED);

        assertThat(split.perRow()).isEqualTo(OPERATOR_NAMED);
    }

    @Test
    void shouldSendBeanReferenceToEachRow() {

        final SaveExpression split = SaveExpression.split(BEAN);

        assertThat(split.callerOnly()).isEmpty();
        assertThat(split.perRow()).isEqualTo(BEAN);
    }
}
