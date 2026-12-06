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

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for the {@link Adaptable} composition chain,
 * {@link AdaptableResult} folding, and {@link BiAdaptable}
 * dual-input adaptation, exercising the full adapter pipeline
 * without mocks.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class AdaptableCompositionIT {

    /** Factor for doubling values in adapter pipelines. */
    private static final int DOUBLE_FACTOR = 2;

    /** Prefix for value fold results. */
    private static final String VALUE_PREFIX = "value:";

    /** Stop message used in short-circuit tests. */
    private static final String INVALID = "Invalid";

    /** Input string for adaptProcess and BiAdaptable tests. */
    private static final String HELLO = "hello";

    @Test
    @DisplayName("Should compose multiple adaptables via then chain")
    void shouldComposeMultipleAdaptablesViaThenChain() {

        // Arrange
        final Adaptable<String, Integer, String> parse = input -> {

            try {

                return AdaptableResult.continueWith(Integer.parseInt(input));
            } catch (final NumberFormatException e) {

                return AdaptableResult.stopWith("Not a number: " + input);
            }
        };
        final Adaptable<Integer, Integer, String> doubler = n -> AdaptableResult.continueWith(n * DOUBLE_FACTOR);
        final Adaptable<Integer, String, String> format = n -> AdaptableResult.continueWith("Result: " + n);

        // Act
        final Adaptable<String, String, String> pipeline = parse.then(doubler).then(format);
        final AdaptableResult<String, String> result = pipeline.adapt("21");

        // Assert
        assertThat(result.fold(Function.identity(), Function.identity())).isEqualTo("Result: 42");
    }

    @Test
    @DisplayName("Should short-circuit on stop in then chain")
    void shouldShortCircuitOnStopInThenChain() {

        // Arrange
        final Adaptable<String, Integer, String> parse = input -> AdaptableResult.stopWith(INVALID);
        final Adaptable<Integer, String, String> format = n -> AdaptableResult.continueWith("ok");

        // Act
        final AdaptableResult<String, String> result = parse.then(format).adapt("bad");

        // Assert
        final String shortCircuit = result.fold(c -> "continued", s -> s);
        assertThat(shortCircuit).isEqualTo(INVALID);
    }

    @Test
    @DisplayName("Should fold continue result")
    void shouldFoldContinueResult() {

        // Arrange
        final AdaptableResult<Integer, String> result = AdaptableResult.continueWith(1);

        // Act / Assert
        final String folded = result.fold(n -> VALUE_PREFIX + n, s -> "stop");
        assertThat(folded).isEqualTo("value:1");
    }

    @Test
    @DisplayName("Should fold stopped result")
    void shouldFoldStoppedResult() {

        // Arrange
        final AdaptableResult<Integer, String> result = AdaptableResult.stopWith("error");

        // Act / Assert
        final String folded = result.fold(n -> VALUE_PREFIX + n, s -> "stop:" + s);
        assertThat(folded).isEqualTo("stop:error");
    }

    @Test
    @DisplayName("Should run full adaptProcess pipeline")
    void shouldRunFullAdaptProcessPipeline() {

        // Arrange
        final Adaptable<String, Integer, String> inputAdapter = s -> AdaptableResult.continueWith(s.length());
        final Adaptable<String, String, String> outputAdapter = Adaptable.identity();
        final Function<Integer, String> process = n -> "Length is " + n;

        // Act
        final String result = Adaptable.adaptProcess(HELLO, inputAdapter, outputAdapter, process);

        // Assert
        assertThat(result).isEqualTo("Length is 5");
    }

    @Test
    @DisplayName("Should compose with Adaptable.of factory")
    void shouldComposeWithAdaptableOfFactory() {

        // Arrange
        final Adaptable<String, Integer, String> step1 = s -> AdaptableResult.continueWith(s.length());
        final Adaptable<Integer, Integer, String> step2 = n -> AdaptableResult.continueWith(n * DOUBLE_FACTOR);
        final Adaptable<Integer, String, String> step3 = n -> AdaptableResult.continueWith(String.valueOf(n));

        // Act
        final Adaptable<String, String, String> composed = Adaptable.of(step1, step2, step3);
        final AdaptableResult<String, String> result = composed.adapt("hi");

        // Assert
        assertThat(result.fold(Function.identity(), Function.identity())).isEqualTo("4");
    }

    @Test
    @DisplayName("Should compose BiAdaptable and fold result")
    void shouldComposeBiAdaptableAndFoldResult() {

        // Arrange
        final BiAdaptable<String, String, Integer, Integer, String> adapter
            = (a, b) -> BiAdaptableResult.continueWith(a.length(), b.length());

        // Act
        final BiAdaptableResult<Integer, Integer, String> result = adapter.adapt(HELLO, "world");

        // Assert
        final int sum = result.fold(Integer::sum, s -> 0);
        final int expectedSum = 10;
        assertThat(sum).isEqualTo(expectedSum);
    }

    @Test
    @DisplayName("Should compose BiToOneAdaptable")
    void shouldComposeBiToOneAdaptable() {

        // Arrange
        final BiToOneAdaptable<String, String, Integer, String> adapter
            = (a, b) -> AdaptableResult.continueWith(a.length() + b.length());

        // Act
        final AdaptableResult<Integer, String> result = adapter.adapt("hi", "there");

        // Assert
        final int expected = 7;
        assertThat(result.fold(Function.identity(), s -> 0)).isEqualTo(expected);
    }
}
