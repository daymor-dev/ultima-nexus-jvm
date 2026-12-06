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
 * Unit tests for {@link BiAdaptable} dual-input composition and chaining.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class BiAdaptableTest {

    /** Non-numeric string used to trigger parse failures. */
    private static final String INVALID_INPUT = "abc";

    /** Expected error message when parsing fails. */
    private static final String PARSE_ERROR = "parse error";

    /** Fallback value returned when the bi-adaptable stops. */
    private static final int STOP_FALLBACK = -1;

    /** A five-character string used to test length-based from. */
    private static final String HELLO = "hello";

    /** Expected sum of two parsed inputs (5 + 10) doubled (10 + 20). */
    private static final int DOUBLED_SUM = 30;

    /** Multiplier applied in the adaptProcess pipeline. */
    private static final int TRIPLE_MULTIPLIER = 3;

    /** Expected identity sum of 1 + 2. */
    private static final int IDENTITY_SUM = 3;

    /** Expected sum of "hi" (2) and "hello" (5) lengths. */
    private static final int LENGTH_SUM = 7;

    /** Expected adaptProcess result for valid inputs. */
    private static final String ADAPT_PROCESS_RESULT = "a:10|b:30";

    /** Expected result for three-composed bi-adaptables. */
    private static final String THREE_COMPOSED_RESULT = "a:10|b:20";

    /** Expected result for four-composed bi-adaptables. */
    private static final String FOUR_COMPOSED_RESULT = "A:10|B:20";

    /**
     * BiAdaptable that parses two Strings to Integers.
     */
    private static final BiAdaptable<String, String, Integer, Integer, String> PARSER = (s1, s2) -> {

        try {

            return BiAdaptableResult.continueWith(Integer.parseInt(s1), Integer.parseInt(s2));
        } catch (final NumberFormatException e) {

            return BiAdaptableResult.stopWith(PARSE_ERROR);
        }
    };

    /**
     * BiAdaptable that doubles two Integers.
     */
    private static final BiAdaptable<Integer, Integer, Integer, Integer, String> DOUBLER
        = (i1, i2) -> BiAdaptableResult.continueWith(i1 * 2, i2 * 2);

    /**
     * BiAdaptable that converts two Integers to Strings.
     */
    private static final BiAdaptable<Integer, Integer, String, String, String> TO_STRING
        = (i1, i2) -> BiAdaptableResult.continueWith("a:" + i1, "b:" + i2);

    @Nested
    class AdaptTests {

        @Test
        void shouldReturnContinueResultWhenAdaptationSucceeds() {

            // Act
            final BiAdaptableResult<Integer, Integer, String> result = PARSER.adapt("10", "20");

            // Assert
            final Integer value = result.fold((a, b) -> a + b, e -> STOP_FALLBACK);
            assertThat(value).isEqualTo(DOUBLED_SUM);
        }

        @Test
        void shouldReturnStoppedResultWhenAdaptationFails() {

            // Act
            final BiAdaptableResult<Integer, Integer, String> result = PARSER.adapt(INVALID_INPUT, "20");

            // Assert
            final String value = result.fold((a, b) -> "", Function.identity());
            assertThat(value).isEqualTo(PARSE_ERROR);
        }
    }

    @Nested
    class ThenTests {

        @Test
        void shouldChainBiAdaptablesWhenFirstContinues() {

            // Arrange
            final BiAdaptable<String, String, Integer, Integer, String> chain = PARSER.then(DOUBLER);

            // Act
            final BiAdaptableResult<Integer, Integer, String> result = chain.adapt("5", "10");

            // Assert
            final Integer value = result.fold((a, b) -> a + b, e -> STOP_FALLBACK);
            assertThat(value).isEqualTo(DOUBLED_SUM);
        }

        @Test
        void shouldShortCircuitWhenFirstStops() {

            // Arrange
            final BiAdaptable<String, String, Integer, Integer, String> chain = PARSER.then(DOUBLER);

            // Act
            final BiAdaptableResult<Integer, Integer, String> result = chain.adapt(INVALID_INPUT, "10");

            // Assert
            final String value = result.fold((a, b) -> "", Function.identity());
            assertThat(value).isEqualTo(PARSE_ERROR);
        }
    }

    @Nested
    class ComposeTests {

        @Test
        void shouldComposeBiAdaptablesWhenBeforeContinues() {

            // Arrange
            final BiAdaptable<String, String, Integer, Integer, String> composed = DOUBLER.compose(PARSER);

            // Act
            final BiAdaptableResult<Integer, Integer, String> result = composed.adapt("5", "10");

            // Assert
            final Integer value = result.fold((a, b) -> a + b, e -> STOP_FALLBACK);
            assertThat(value).isEqualTo(DOUBLED_SUM);
        }

        @Test
        void shouldShortCircuitWhenBeforeStops() {

            // Arrange
            final BiAdaptable<String, String, Integer, Integer, String> composed = DOUBLER.compose(PARSER);

            // Act
            final BiAdaptableResult<Integer, Integer, String> result = composed.adapt(INVALID_INPUT, "10");

            // Assert
            final String value = result.fold((a, b) -> "", Function.identity());
            assertThat(value).isEqualTo(PARSE_ERROR);
        }
    }

    @Nested
    class AdaptProcessTests {

        @Test
        void shouldProcessTwoInputsThroughFullPipelineWhenValid() {

            // Act
            final String result = BiAdaptable.adaptProcess("5", "10", PARSER, TO_STRING, v -> v * 2,
                v -> v * TRIPLE_MULTIPLIER, (a, b) -> a + "|" + b);

            // Assert
            assertThat(result).isEqualTo(ADAPT_PROCESS_RESULT);
        }

        @Test
        void shouldReturnStopValueWhenInputAdapterStops() {

            // Act
            final String result = BiAdaptable.adaptProcess(INVALID_INPUT, "10", PARSER, TO_STRING, v -> v * 2,
                v -> v * TRIPLE_MULTIPLIER, (a, b) -> a + "|" + b);

            // Assert
            assertThat(result).isEqualTo(PARSE_ERROR);
        }
    }

    @Nested
    class IdentityTests {

        @Test
        void shouldReturnSameValuesWhenIdentityApplied() {

            // Arrange
            final BiAdaptable<Integer, Integer, Integer, Integer, String> identity = BiAdaptable.identity();

            // Act
            final BiAdaptableResult<Integer, Integer, String> result = identity.adapt(1, 2);

            // Assert
            final Integer value = result.fold((a, b) -> a + b, e -> STOP_FALLBACK);
            assertThat(value).isEqualTo(IDENTITY_SUM);
        }
    }

    @Nested
    class FromTests {

        @Test
        void shouldCreateBiAdaptableThatAlwaysContinues() {

            // Arrange
            final BiAdaptable<String, String, Integer, Integer, String> fromLength
                = BiAdaptable.from(String::length, String::length);

            // Act
            final BiAdaptableResult<Integer, Integer, String> result = fromLength.adapt("hi", HELLO);

            // Assert
            final Integer value = result.fold((a, b) -> a + b, e -> STOP_FALLBACK);
            assertThat(value).isEqualTo(LENGTH_SUM);
        }
    }

    @Nested
    class OfTests {

        @Test
        void shouldComposeWithTwoBiAdaptables() {

            // Arrange
            final BiAdaptable<String, String, Integer, Integer, String> composed = BiAdaptable.of(PARSER, DOUBLER);

            // Act
            final Integer value = composed.adapt("5", "10").fold((a, b) -> a + b, e -> STOP_FALLBACK);

            // Assert
            assertThat(value).isEqualTo(DOUBLED_SUM);
        }

        @Test
        void shouldComposeWithThreeBiAdaptables() {

            // Arrange
            final BiAdaptable<String, String, String, String, String> composed
                = BiAdaptable.of(PARSER, DOUBLER, TO_STRING);

            // Act
            final String value = composed.adapt("5", "10").fold((a, b) -> a + "|" + b, Function.identity());

            // Assert
            assertThat(value).isEqualTo(THREE_COMPOSED_RESULT);
        }

        @Test
        void shouldComposeWithFourBiAdaptables() {

            // Arrange
            final BiAdaptable<String, String, String, String, String> toUpper
                = BiAdaptable.from(String::toUpperCase, String::toUpperCase);
            final BiAdaptable<String, String, String, String, String> composed
                = BiAdaptable.of(PARSER, DOUBLER, TO_STRING, toUpper);

            // Act
            final String value = composed.adapt("5", "10").fold((a, b) -> a + "|" + b, Function.identity());

            // Assert
            assertThat(value).isEqualTo(FOUR_COMPOSED_RESULT);
        }
    }
}
