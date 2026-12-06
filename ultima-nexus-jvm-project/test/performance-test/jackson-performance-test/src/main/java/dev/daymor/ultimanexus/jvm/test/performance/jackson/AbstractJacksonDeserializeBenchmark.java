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

package dev.daymor.ultimanexus.jvm.test.performance.jackson;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.infra.Blackhole;
import org.openjdk.jmh.results.format.ResultFormatType;
import org.openjdk.jmh.runner.Runner;
import org.openjdk.jmh.runner.RunnerException;
import org.openjdk.jmh.runner.options.Options;
import org.openjdk.jmh.runner.options.OptionsBuilder;

/**
 * Abstract JMH benchmark for Jackson deserialization.
 *
 * <p>
 * Measures the throughput of
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.jackson.serializer.JacksonSerializer#deserialize(Object, Class)}
 * using the JSON strings and types provided by
 * {@link JacksonBenchmarkSpec}. Concrete subclasses must provide
 * JMH annotations and implement all spec methods. The benchmark
 * can be disabled via
 * {@link JacksonBenchmarkSpec#supportsDeserialize()}.
 * </p>
 *
 * {@snippet :
 * @State(Scope.Benchmark)
 * @Warmup(iterations = 3, time = 1)
 * @Measurement(iterations = 5, time = 1)
 * @Fork(1)
 * @BenchmarkMode(Mode.Throughput)
 * @OutputTimeUnit(TimeUnit.SECONDS)
 * public class MyJacksonDeserializePT extends AbstractJacksonDeserializeBenchmark {
 *
 *     // implement JacksonBenchmarkSpec methods...
 * }
 * }
 *
 * @author Malcolm Roz&eacute;
 * @see    JacksonBenchmarkSpec
 * @since  0.9.0
 */
public abstract class AbstractJacksonDeserializeBenchmark implements JacksonBenchmarkSpec {

    /**
     * Benchmarks JSON-to-object deserialization.
     *
     * @param bh The JMH blackhole to consume results.
     */
    @Benchmark
    public void benchmarkDeserialize(final Blackhole bh) {

        if (!supportsDeserialize()) {

            return;
        }
        bh.consume(getSerializer().deserialize(getSmallJson(), getSmallObjectType()));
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
    @DisplayName("Run Jackson deserialization benchmarks")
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
