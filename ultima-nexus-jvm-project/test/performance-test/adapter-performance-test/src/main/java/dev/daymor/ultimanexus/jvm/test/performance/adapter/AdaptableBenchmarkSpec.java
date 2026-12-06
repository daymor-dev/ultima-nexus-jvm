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

package dev.daymor.ultimanexus.jvm.test.performance.adapter;

import java.util.function.Function;

import dev.daymor.ultimanexus.jvm.adapter.Adaptable;

/**
 * Contract for Adaptable performance benchmarks.
 *
 * <p>
 * Defines the template methods that concrete benchmark classes
 * must implement to provide the adapters, functions, and
 * composition building blocks used by
 * {@link AbstractAdaptableBenchmark}. Each method supplies a
 * fresh instance to avoid JMH dead-code elimination.
 * </p>
 *
 * <p>
 * Individual benchmarks can be selectively disabled by overriding
 * the corresponding {@code supports*()} method to return
 * {@code false}.
 * </p>
 *
 * {@snippet :
 * @State(Scope.Benchmark)
 * @Warmup(iterations = 3, time = 1)
 * @Measurement(iterations = 5, time = 1)
 * @Fork(1)
 * @BenchmarkMode(Mode.AverageTime)
 * @OutputTimeUnit(TimeUnit.NANOSECONDS)
 * public class MyAdaptablePT extends AbstractAdaptableBenchmark {
 *
 *     @Override
 *     public Adaptable<String, String, String> createSingleAdapter() {
 *
 *         return Adaptable.from(String::toUpperCase);
 *     }
 *
 *     @Override
 *     public Function<String, String> createFunction() {
 *
 *         return String::toUpperCase;
 *     }
 *
 *     @Override
 *     public Adaptable<String, String, String> createInputAdapter() {
 *
 *         return Adaptable.from(String::trim);
 *     }
 *
 *     @Override
 *     public Adaptable<String, String, String> createOutputAdapter() {
 *
 *         return Adaptable.from(String::toUpperCase);
 *     }
 *
 *     @Override
 *     public Function<String, String> createProcess() {
 *
 *         return s -> s + "-processed";
 *     }
 * }
 * }
 *
 * @author Malcolm Roz&eacute;
 * @see    AbstractAdaptableBenchmark
 * @see    Adaptable
 * @since  0.9.0
 */
public interface AdaptableBenchmarkSpec {

    /**
     * Creates a single {@link Adaptable} for chain benchmarks.
     *
     * @return A new Adaptable instance.
     */
    Adaptable<String, String, String> createSingleAdapter();

    /**
     * Creates a raw {@link java.util.function.Function} for
     * comparing plain function invocation against Adaptable
     * wrapping overhead.
     *
     * @return A new function instance.
     */
    Function<String, String> createFunction();

    /**
     * Creates an input adapter for
     * {@link Adaptable#adaptProcess} benchmarks.
     *
     * @return A new Adaptable for input adaptation.
     */
    Adaptable<String, String, String> createInputAdapter();

    /**
     * Creates an output adapter for
     * {@link Adaptable#adaptProcess} benchmarks.
     *
     * @return A new Adaptable for output adaptation.
     */
    Adaptable<String, String, String> createOutputAdapter();

    /**
     * Creates a processing function for
     * {@link Adaptable#adaptProcess} benchmarks.
     *
     * @return A new processing function.
     */
    Function<String, String> createProcess();

    /**
     * Whether the identity benchmark is enabled.
     * Override and return {@code false} to skip.
     *
     * @return {@code true} to run the benchmark (default).
     */
    default boolean supportsIdentity() {

        return true;
    }

    /**
     * Whether the single-adapter chain benchmark is enabled.
     * Override and return {@code false} to skip.
     *
     * @return {@code true} to run the benchmark (default).
     */
    default boolean supportsChainOf1() {

        return true;
    }

    /**
     * Whether the two-adapter chain benchmark is enabled.
     * Override and return {@code false} to skip.
     *
     * @return {@code true} to run the benchmark (default).
     */
    default boolean supportsChainOf2() {

        return true;
    }

    /**
     * Whether the four-adapter chain benchmark is enabled.
     * Override and return {@code false} to skip.
     *
     * @return {@code true} to run the benchmark (default).
     */
    default boolean supportsChainOf4() {

        return true;
    }

    /**
     * Whether the raw function benchmark is enabled.
     * Override and return {@code false} to skip.
     *
     * @return {@code true} to run the benchmark (default).
     */
    default boolean supportsRawFunction() {

        return true;
    }

    /**
     * Whether the from-function benchmark is enabled.
     * Override and return {@code false} to skip.
     *
     * @return {@code true} to run the benchmark (default).
     */
    default boolean supportsFromFunction() {

        return true;
    }

    /**
     * Whether the adapt-process benchmark is enabled.
     * Override and return {@code false} to skip.
     *
     * @return {@code true} to run the benchmark (default).
     */
    default boolean supportsAdaptProcess() {

        return true;
    }
}
