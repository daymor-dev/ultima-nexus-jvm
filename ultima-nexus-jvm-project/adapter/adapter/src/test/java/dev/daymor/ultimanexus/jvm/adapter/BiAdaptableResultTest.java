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

package dev.daymor.ultimanexus.jvm.adapter;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link BiAdaptableResult} continue and stopped states.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class BiAdaptableResultTest {

    /** First continue value used across tests. */
    private static final int FIRST_VALUE = 42;

    /** Second continue value used across tests. */
    private static final double SECOND_VALUE = 2.72;

    /** Stop value used across stopped-result tests. */
    private static final String STOP_VALUE = "error";

    /** Prefix for the stopped branch of fold. */
    private static final String ERROR_PREFIX = "error:";

    /** Stop value used in the fold-stopped test. */
    private static final String FAIL_VALUE = "fail";

    @Nested
    class ContinueWithTests {

        @Test
        void shouldCreateContinueResultWhenTwoValuesProvided() {

            // Act
            final BiAdaptableResult<Integer, Double, String> result
                = BiAdaptableResult.continueWith(FIRST_VALUE, SECOND_VALUE);

            // Assert
            assertThat(result).isInstanceOf(BiAdaptableResult.Continue.class);
            final BiAdaptableResult.Continue<Integer, Double, String> cont
                = (BiAdaptableResult.Continue<Integer, Double, String>) result;
            assertThat(cont.value1()).isEqualTo(FIRST_VALUE);
            assertThat(cont.value2()).isEqualTo(SECOND_VALUE);
        }
    }

    @Nested
    class StopWithTests {

        @Test
        void shouldCreateStoppedResultWhenValueProvided() {

            // Act
            final BiAdaptableResult<Integer, Double, String> result = BiAdaptableResult.stopWith(STOP_VALUE);

            // Assert
            assertThat(result).isInstanceOf(BiAdaptableResult.Stopped.class);
            assertThat(((BiAdaptableResult.Stopped<Integer, Double, String>) result).value()).isEqualTo(STOP_VALUE);
        }
    }

    @Nested
    class FoldTests {

        @Test
        void shouldApplyOnContinueFunctionWhenContinueResult() {

            // Arrange
            final BiAdaptableResult<Integer, Double, String> result
                = BiAdaptableResult.continueWith(FIRST_VALUE, SECOND_VALUE);

            // Act
            final String folded = result.fold((v1, v2) -> v1 + "+" + v2, e -> ERROR_PREFIX + e);

            // Assert
            assertThat(folded).isEqualTo(FIRST_VALUE + "+" + SECOND_VALUE);
        }

        @Test
        void shouldApplyOnStoppedFunctionWhenStoppedResult() {

            // Arrange
            final BiAdaptableResult<Integer, Double, String> result = BiAdaptableResult.stopWith(FAIL_VALUE);

            // Act
            final String folded = result.fold((v1, v2) -> v1 + "+" + v2, e -> ERROR_PREFIX + e);

            // Assert
            assertThat(folded).isEqualTo(ERROR_PREFIX + FAIL_VALUE);
        }
    }
}
