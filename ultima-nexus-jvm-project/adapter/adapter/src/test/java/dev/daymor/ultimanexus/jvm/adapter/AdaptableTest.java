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
 * Unit tests for {@link Adaptable} composition, chaining, and identity.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class AdaptableTest {

    /** Non-numeric string used to trigger parse failures. */
    private static final String INVALID_INPUT = "abc";

    /** Prefix for the error message when parsing an invalid number. */
    private static final String INVALID_NUMBER_PREFIX = "Invalid number: ";

    /** Expected error message when parsing an invalid number. */
    private static final String INVALID_NUMBER_ERROR = INVALID_NUMBER_PREFIX + INVALID_INPUT;

    /** Fallback value returned when the adaptable stops. */
    private static final int STOP_FALLBACK = -1;

    /** String used in identity and from tests. */
    private static final String HELLO = "hello";

    /** Expected integer result for Adaptable.from(String::length). */
    private static final int HELLO_LENGTH = 5;

    /** Value used for testing the parser adaptable. */
    private static final int PARSED_VALUE = 42;

    /** Input for compose and then tests. */
    private static final String HALF_INPUT = "21";

    /** Input for adaptProcess and of tests. */
    private static final String TEN_INPUT = "10";

    /** Expected doubled value of 10. */
    private static final int DOUBLED_TEN = 20;

    /** Prefix prepended by the TO_STRING adaptable. */
    private static final String RESULT_PREFIX = "result:";

    /**
     * Adaptable that parses a String to an Integer, stopping on failure.
     */
    private static final Adaptable<String, Integer, String> PARSER = input -> {

        try {

            return AdaptableResult.continueWith(Integer.parseInt(input));
        } catch (final NumberFormatException e) {

            return AdaptableResult.stopWith(INVALID_NUMBER_PREFIX + input);
        }
    };

    /**
     * Adaptable that doubles an Integer.
     */
    private static final Adaptable<Integer, Integer, String> DOUBLER = input -> AdaptableResult.continueWith(input * 2);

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
            final AdaptableResult<Integer, String> result = PARSER.adapt(String.valueOf(PARSED_VALUE));

            // Assert
            final Integer value = result.fold(Function.identity(), e -> STOP_FALLBACK);
            assertThat(value).isEqualTo(PARSED_VALUE);
        }

        @Test
        void shouldReturnStoppedResultWhenAdaptationFails() {

            // Act
            final AdaptableResult<Integer, String> result = PARSER.adapt(INVALID_INPUT);

            // Assert
            final String value = result.fold(v -> "", Function.identity());
            assertThat(value).isEqualTo(INVALID_NUMBER_ERROR);
        }
    }

    @Nested
    class ThenTests {

        @Test
        void shouldChainAdaptablesWhenFirstContinues() {

            // Arrange
            final Adaptable<String, Integer, String> chain = PARSER.then(DOUBLER);

            // Act
            final AdaptableResult<Integer, String> result = chain.adapt(HALF_INPUT);

            // Assert
            final Integer value = result.fold(Function.identity(), e -> STOP_FALLBACK);
            assertThat(value).isEqualTo(PARSED_VALUE);
        }

        @Test
        void shouldShortCircuitWhenFirstStops() {

            // Arrange
            final Adaptable<String, Integer, String> chain = PARSER.then(DOUBLER);

            // Act
            final AdaptableResult<Integer, String> result = chain.adapt(INVALID_INPUT);

            // Assert
            final String value = result.fold(v -> "", Function.identity());
            assertThat(value).isEqualTo(INVALID_NUMBER_ERROR);
        }
    }

    @Nested
    class ComposeTests {

        @Test
        void shouldComposeAdaptablesWhenBeforeContinues() {

            // Arrange
            final Adaptable<String, Integer, String> composed = DOUBLER.compose(PARSER);

            // Act
            final AdaptableResult<Integer, String> result = composed.adapt(HALF_INPUT);

            // Assert
            final Integer value = result.fold(Function.identity(), e -> STOP_FALLBACK);
            assertThat(value).isEqualTo(PARSED_VALUE);
        }

        @Test
        void shouldShortCircuitWhenBeforeStops() {

            // Arrange
            final Adaptable<String, Integer, String> composed = DOUBLER.compose(PARSER);

            // Act
            final AdaptableResult<Integer, String> result = composed.adapt(INVALID_INPUT);

            // Assert
            final String value = result.fold(v -> "", Function.identity());
            assertThat(value).isEqualTo(INVALID_NUMBER_ERROR);
        }
    }

    @Nested
    class AdaptProcessTests {

        @Test
        void shouldProcessInputThroughFullPipelineWhenValid() {

            // Act
            final String result = Adaptable.adaptProcess(HALF_INPUT, PARSER, TO_STRING, v -> v * 2);

            // Assert
            assertThat(result).isEqualTo(RESULT_PREFIX + PARSED_VALUE);
        }

        @Test
        void shouldReturnStopValueWhenInputAdapterStops() {

            // Act
            final String result = Adaptable.adaptProcess(INVALID_INPUT, PARSER, TO_STRING, v -> v * 2);

            // Assert
            assertThat(result).isEqualTo(INVALID_NUMBER_ERROR);
        }
    }

    @Nested
    class IdentityTests {

        @Test
        void shouldReturnSameValueWhenIdentityApplied() {

            // Arrange
            final Adaptable<String, String, String> identity = Adaptable.identity();

            // Act
            final AdaptableResult<String, String> result = identity.adapt(HELLO);

            // Assert
            final String value = result.fold(Function.identity(), Function.identity());
            assertThat(value).isEqualTo(HELLO);
        }
    }

    @Nested
    class FromTests {

        @Test
        void shouldCreateAdaptableThatAlwaysContinues() {

            // Arrange
            final Adaptable<String, Integer, String> fromLength = Adaptable.from(String::length);

            // Act
            final AdaptableResult<Integer, String> result = fromLength.adapt(HELLO);

            // Assert
            final Integer value = result.fold(Function.identity(), e -> STOP_FALLBACK);
            assertThat(value).isEqualTo(HELLO_LENGTH);
        }
    }

    @Nested
    class OfTests {

        @Test
        void shouldComposeWithTwoAdaptables() {

            // Arrange
            final Adaptable<String, Integer, String> composed = Adaptable.of(PARSER, DOUBLER);

            // Act
            final Integer value = composed.adapt(TEN_INPUT).fold(Function.identity(), e -> STOP_FALLBACK);

            // Assert
            assertThat(value).isEqualTo(DOUBLED_TEN);
        }

        @Test
        void shouldComposeWithThreeAdaptables() {

            // Arrange
            final Adaptable<String, String, String> composed = Adaptable.of(PARSER, DOUBLER, TO_STRING);

            // Act
            final String value = composed.adapt(TEN_INPUT).fold(Function.identity(), Function.identity());

            // Assert
            assertThat(value).isEqualTo(RESULT_PREFIX + DOUBLED_TEN);
        }

        @Test
        void shouldComposeWithFourAdaptables() {

            // Arrange
            final Adaptable<String, String, String> toUpper = Adaptable.from(String::toUpperCase);
            final Adaptable<String, String, String> composed = Adaptable.of(PARSER, DOUBLER, TO_STRING, toUpper);

            // Act
            final String value = composed.adapt(TEN_INPUT).fold(Function.identity(), Function.identity());

            // Assert
            assertThat(value).isEqualTo("RESULT:" + DOUBLED_TEN);
        }
    }
}
