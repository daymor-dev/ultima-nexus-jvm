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

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.infra.Blackhole;
import org.openjdk.jmh.results.format.ResultFormatType;
import org.openjdk.jmh.runner.Runner;
import org.openjdk.jmh.runner.RunnerException;
import org.openjdk.jmh.runner.options.Options;
import org.openjdk.jmh.runner.options.OptionsBuilder;

import dev.daymor.ultimanexus.jvm.adapter.Adaptable;

/**
 * Abstract JMH benchmark for {@link Adaptable} operations.
 *
 * <p>
 * Provides benchmark methods that measure the performance of
 * Adaptable identity, chain composition ({@code then}), static
 * factory composition ({@code of}), raw function invocation,
 * {@code from(Function)} wrapping, and the full
 * {@code adaptProcess} pipeline. Uses template methods from
 * {@link AdaptableBenchmarkSpec} to obtain the adapters and
 * functions under test.
 * </p>
 *
 * <p>
 * Concrete subclasses must be annotated with JMH annotations
 * ({@code @State}, {@code @Warmup}, {@code @Measurement},
 * {@code @Fork}, {@code @BenchmarkMode}, {@code @OutputTimeUnit})
 * and implement all {@link AdaptableBenchmarkSpec} methods.
 * Individual benchmarks can be disabled via the corresponding
 * {@code supports*()} methods.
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
 * @see    AdaptableBenchmarkSpec
 * @see    Adaptable
 * @since  0.9.0
 */
public abstract class AbstractAdaptableBenchmark implements AdaptableBenchmarkSpec {

    /**
     * The input string used across all benchmarks.
     */
    private static final String INPUT = "benchmark-input";

    /**
     * Benchmarks {@link Adaptable#identity()}.
     *
     * @param bh The JMH blackhole to consume results.
     */
    @Benchmark
    public void benchmarkIdentity(final Blackhole bh) {

        if (!supportsIdentity()) {

            return;
        }
        bh.consume(Adaptable.identity().adapt(INPUT));
    }

    /**
     * Benchmarks a single adapter invocation.
     *
     * @param bh The JMH blackhole to consume results.
     */
    @Benchmark
    public void benchmarkChainOf1(final Blackhole bh) {

        if (!supportsChainOf1()) {

            return;
        }
        bh.consume(createSingleAdapter().adapt(INPUT));
    }

    /**
     * Benchmarks a chain of two adapters via {@code then}.
     *
     * @param bh The JMH blackhole to consume results.
     */
    @Benchmark
    public void benchmarkChainOf2(final Blackhole bh) {

        if (!supportsChainOf2()) {

            return;
        }
        bh.consume(createSingleAdapter().then(createSingleAdapter()).adapt(INPUT));
    }

    /**
     * Benchmarks a chain of four adapters via
     * {@link Adaptable#of(Adaptable, Adaptable, Adaptable, Adaptable)}.
     *
     * @param bh The JMH blackhole to consume results.
     */
    @Benchmark
    public void benchmarkChainOf4(final Blackhole bh) {

        if (!supportsChainOf4()) {

            return;
        }
        bh.consume(
            Adaptable.of(createSingleAdapter(), createSingleAdapter(), createSingleAdapter(), createSingleAdapter())
                .adapt(INPUT));
    }

    /**
     * Benchmarks a raw function invocation as a baseline for
     * measuring Adaptable wrapping overhead.
     *
     * @param bh The JMH blackhole to consume results.
     */
    @Benchmark
    public void benchmarkRawFunction(final Blackhole bh) {

        if (!supportsRawFunction()) {

            return;
        }
        bh.consume(createFunction().apply(INPUT));
    }

    /**
     * Benchmarks {@link Adaptable#from} wrapping a function.
     *
     * @param bh The JMH blackhole to consume results.
     */
    @Benchmark
    public void benchmarkFromFunction(final Blackhole bh) {

        if (!supportsFromFunction()) {

            return;
        }
        bh.consume(Adaptable.from(createFunction()).adapt(INPUT));
    }

    /**
     * Benchmarks the full
     * {@link Adaptable#adaptProcess} pipeline.
     *
     * @param bh The JMH blackhole to consume results.
     */
    @Benchmark
    public void benchmarkAdaptProcess(final Blackhole bh) {

        if (!supportsAdaptProcess()) {

            return;
        }
        bh.consume(Adaptable.adaptProcess(INPUT, createInputAdapter(), createOutputAdapter(), createProcess()));
    }

    /**
     * JUnit entry point that runs all JMH benchmarks in this
     * class via JMH's {@link Runner}.
     *
     * @throws RunnerException     If the benchmark run fails.
     * @throws java.io.IOException If the result directory cannot
     *                             be created.
     */
    @Test
    @DisplayName("Run Adaptable benchmarks")
    void runBenchmarks() throws RunnerException, java.io.IOException {

        final String className = getClass().getSimpleName();
        final java.nio.file.Path resultFile = java.nio.file.Path.of("build/reports/jmh/" + className + ".json");
        final java.nio.file.Path parent = resultFile.getParent();

        if (parent != null) {

            java.nio.file.Files.createDirectories(parent);
        }
        final Options opt = new OptionsBuilder().include(className)
            .result(resultFile.toString())
            .resultFormat(ResultFormatType.JSON)
            .build();
        new Runner(opt).run();
    }
}
