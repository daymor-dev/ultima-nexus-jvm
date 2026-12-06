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
 * Unit tests for {@link AdaptableResult} continue and stopped states.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class AdaptableResultTest {

    /** Integer value used across continue-result tests. */
    private static final int CONTINUE_VALUE = 42;

    /** Stop value used across stopped-result tests. */
    private static final String STOP_VALUE = "error";

    /** Prefix for the continue branch of fold. */
    private static final String VALUE_PREFIX = "value:";

    /** Prefix for the stopped branch of fold. */
    private static final String ERROR_PREFIX = "error:";

    /** Stop value used in the fold-stopped test. */
    private static final String FAIL_VALUE = "fail";

    @Nested
    class ContinueWithTests {

        @Test
        void shouldCreateContinueResultWhenValueProvided() {

            // Act
            final AdaptableResult<Integer, String> result = AdaptableResult.continueWith(CONTINUE_VALUE);

            // Assert
            assertThat(result).isInstanceOf(AdaptableResult.Continue.class);
            assertThat(((AdaptableResult.Continue<Integer, String>) result).value()).isEqualTo(CONTINUE_VALUE);
        }
    }

    @Nested
    class StopWithTests {

        @Test
        void shouldCreateStoppedResultWhenValueProvided() {

            // Act
            final AdaptableResult<Integer, String> result = AdaptableResult.stopWith(STOP_VALUE);

            // Assert
            assertThat(result).isInstanceOf(AdaptableResult.Stopped.class);
            assertThat(((AdaptableResult.Stopped<Integer, String>) result).value()).isEqualTo(STOP_VALUE);
        }
    }

    @Nested
    class FoldTests {

        @Test
        void shouldApplyOnContinueFunctionWhenContinueResult() {

            // Arrange
            final AdaptableResult<Integer, String> result = AdaptableResult.continueWith(CONTINUE_VALUE);

            // Act
            final String folded = result.fold(v -> VALUE_PREFIX + v, e -> ERROR_PREFIX + e);

            // Assert
            assertThat(folded).isEqualTo(VALUE_PREFIX + CONTINUE_VALUE);
        }

        @Test
        void shouldApplyOnStoppedFunctionWhenStoppedResult() {

            // Arrange
            final AdaptableResult<Integer, String> result = AdaptableResult.stopWith(FAIL_VALUE);

            // Act
            final String folded = result.fold(v -> VALUE_PREFIX + v, e -> ERROR_PREFIX + e);

            // Assert
            assertThat(folded).isEqualTo(ERROR_PREFIX + FAIL_VALUE);
        }
    }
}
