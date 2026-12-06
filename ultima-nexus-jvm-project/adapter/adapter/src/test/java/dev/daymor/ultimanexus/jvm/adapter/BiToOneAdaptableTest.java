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

import java.util.function.Function;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link BiToOneAdaptable} dual-to-single-output
 * composition and chaining.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class BiToOneAdaptableTest {

    /** Non-numeric string used to trigger parse failures. */
    private static final String INVALID_INPUT = "abc";

    /** Expected error message when parsing fails. */
    private static final String PARSE_ERROR = "parse error";

    /** Fallback value returned when the adaptable stops. */
    private static final int STOP_FALLBACK = -1;

    /** String value used in identity and from tests. */
    private static final String HELLO = "hello";

    /** Integer value used in identity tests. */
    private static final int IDENTITY_VALUE = 42;

    /** Expected sum of 10 + 20. */
    private static final int SUM_30 = 30;

    /** Expected sum of 5 + 10. */
    private static final int SUM_15 = 15;

    /** Prefix prepended by the TO_STRING adaptable. */
    private static final String RESULT_PREFIX = "result:";

    /** Expected result for adaptProcess and of-three composition. */
    private static final String RESULT_15 = RESULT_PREFIX + SUM_15;

    /** Expected result for then-chain (result:30). */
    private static final String RESULT_30 = RESULT_PREFIX + SUM_30;

    /** Stop value used in the short-circuit test. */
    private static final String STOPPED_VALUE = "stopped";

    /** Suffix appended in from/concat tests. */
    private static final String WORLD_SUFFIX = " world";

    /**
     * BiAdaptable that parses two Strings to Integers.
     */
    private static final BiAdaptable<String, String, Integer, Integer, String> BI_PARSER = (s1, s2) -> {

        try {

            return BiAdaptableResult.continueWith(Integer.parseInt(s1), Integer.parseInt(s2));
        } catch (final NumberFormatException e) {

            return BiAdaptableResult.stopWith(PARSE_ERROR);
        }
    };

    /**
     * BiToOneAdaptable that sums two Integers.
     */
    private static final BiToOneAdaptable<Integer, Integer, Integer, String> SUMMER
        = (a, b) -> AdaptableResult.continueWith(a + b);

    /**
     * Adaptable that converts an Integer to a String.
     */
    private static final Adaptable<Integer, String, String> TO_STRING
        = input -> AdaptableResult.continueWith(RESULT_PREFIX + input);

    @Nested
    class AdaptTests {

        @Test
        void shouldReturnContinueResultWhenAdaptationSucceeds() {

            // Act
            final AdaptableResult<Integer, String> result = SUMMER.adapt(10, 20);

            // Assert
            final Integer value = result.fold(Function.identity(), e -> STOP_FALLBACK);
            assertThat(value).isEqualTo(SUM_30);
        }
    }

    @Nested
    class ThenTests {

        @Test
        void shouldChainWithAdaptableWhenContinues() {

            // Arrange
            final BiToOneAdaptable<Integer, Integer, String, String> chain = SUMMER.then(TO_STRING);

            // Act
            final AdaptableResult<String, String> result = chain.adapt(10, 20);

            // Assert
            final String value = result.fold(Function.identity(), Function.identity());
            assertThat(value).isEqualTo(RESULT_30);
        }

        @Test
        void shouldShortCircuitWhenFirstStops() {

            // Arrange
            final BiToOneAdaptable<Integer, Integer, Integer, String> stopping
                = (a, b) -> AdaptableResult.stopWith(STOPPED_VALUE);
            final BiToOneAdaptable<Integer, Integer, String, String> chain = stopping.then(TO_STRING);

            // Act
            final AdaptableResult<String, String> result = chain.adapt(10, 20);

            // Assert
            final String value = result.fold(Function.identity(), Function.identity());
            assertThat(value).isEqualTo(STOPPED_VALUE);
        }
    }

    @Nested
    class ComposeTests {

        @Test
        void shouldComposeWithBiAdaptableWhenBeforeContinues() {

            // Arrange
            final BiToOneAdaptable<String, String, Integer, String> composed = SUMMER.compose(BI_PARSER);

            // Act
            final AdaptableResult<Integer, String> result = composed.adapt("10", "20");

            // Assert
            final Integer value = result.fold(Function.identity(), e -> STOP_FALLBACK);
            assertThat(value).isEqualTo(SUM_30);
        }

        @Test
        void shouldShortCircuitWhenBeforeStops() {

            // Arrange
            final BiToOneAdaptable<String, String, Integer, String> composed = SUMMER.compose(BI_PARSER);

            // Act
            final AdaptableResult<Integer, String> result = composed.adapt(INVALID_INPUT, "20");

            // Assert
            final String value = result.fold(v -> "", Function.identity());
            assertThat(value).isEqualTo(PARSE_ERROR);
        }
    }

    @Nested
    class AdaptProcessTests {

        @Test
        void shouldProcessTwoInputsThroughFullPipelineWhenValid() {

            // Act
            final String result = BiToOneAdaptable.adaptProcess("5", "10", BI_PARSER, TO_STRING, Integer::sum);

            // Assert
            assertThat(result).isEqualTo(RESULT_15);
        }

        @Test
        void shouldReturnStopValueWhenInputAdapterStops() {

            // Act
            final String result
                = BiToOneAdaptable.adaptProcess(INVALID_INPUT, "10", BI_PARSER, TO_STRING, Integer::sum);

            // Assert
            assertThat(result).isEqualTo(PARSE_ERROR);
        }
    }

    @Nested
    class LeftIdentityTests {

        @Test
        void shouldReturnLeftInputWhenLeftIdentityApplied() {

            // Arrange
            final BiToOneAdaptable<String, Integer, String, Object> left = BiToOneAdaptable.leftIdentity();

            // Act
            final AdaptableResult<String, Object> result = left.adapt(HELLO, IDENTITY_VALUE);

            // Assert
            final String value = result.fold(Function.identity(), e -> "");
            assertThat(value).isEqualTo(HELLO);
        }
    }

    @Nested
    class RightIdentityTests {

        @Test
        void shouldReturnRightInputWhenRightIdentityApplied() {

            // Arrange
            final BiToOneAdaptable<String, Integer, Integer, Object> right = BiToOneAdaptable.rightIdentity();

            // Act
            final AdaptableResult<Integer, Object> result = right.adapt(HELLO, IDENTITY_VALUE);

            // Assert
            final Integer value = result.fold(Function.identity(), e -> STOP_FALLBACK);
            assertThat(value).isEqualTo(IDENTITY_VALUE);
        }
    }

    @Nested
    class FromTests {

        @Test
        void shouldCreateBiToOneAdaptableThatAlwaysContinues() {

            // Arrange
            final BiToOneAdaptable<String, String, String, Object> concat = BiToOneAdaptable.from((a, b) -> a + b);

            // Act
            final AdaptableResult<String, Object> result = concat.adapt(HELLO, WORLD_SUFFIX);

            // Assert
            final String value = result.fold(Function.identity(), e -> "");
            assertThat(value).isEqualTo(HELLO + WORLD_SUFFIX);
        }
    }

    @Nested
    class OfTests {

        @Test
        void shouldComposeWithBiToOneAndAdaptable() {

            // Arrange
            final BiToOneAdaptable<Integer, Integer, String, String> composed = BiToOneAdaptable.of(SUMMER, TO_STRING);

            // Act
            final AdaptableResult<String, String> result = composed.adapt(5, 10);

            // Assert
            final String value = result.fold(Function.identity(), Function.identity());
            assertThat(value).isEqualTo(RESULT_15);
        }

        @Test
        void shouldComposeWithBiAdaptableAndBiToOne() {

            // Arrange
            final BiToOneAdaptable<String, String, Integer, String> composed = BiToOneAdaptable.of(BI_PARSER, SUMMER);

            // Act
            final AdaptableResult<Integer, String> result = composed.adapt("5", "10");

            // Assert
            final Integer value = result.fold(Function.identity(), e -> STOP_FALLBACK);
            assertThat(value).isEqualTo(SUM_15);
        }

        @Test
        void shouldComposeWithBiAdaptableBiToOneAndAdaptable() {

            // Arrange
            final BiToOneAdaptable<String, String, String, String> composed
                = BiToOneAdaptable.of(BI_PARSER, SUMMER, TO_STRING);

            // Act
            final AdaptableResult<String, String> result = composed.adapt("5", "10");

            // Assert
            final String value = result.fold(Function.identity(), Function.identity());
            assertThat(value).isEqualTo(RESULT_15);
        }
    }
}
