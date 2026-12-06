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

package dev.daymor.ultimanexus.jvm.test.performance.spring.readable;

import java.net.URI;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.infra.Blackhole;
import org.openjdk.jmh.results.format.ResultFormatType;
import org.openjdk.jmh.runner.Runner;
import org.openjdk.jmh.runner.RunnerException;
import org.openjdk.jmh.runner.options.Options;
import org.openjdk.jmh.runner.options.OptionsBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.http.MediaType;

import dev.daymor.ultimanexus.jvm.test.performance.spring.AbstractSpringEndpointBenchmark;

/**
 * Abstract JMH benchmark for read-side Spring REST endpoints.
 *
 * <p>
 * Seeds a single entity via POST during
 * {@link #afterContextStarted(ConfigurableApplicationContext)}
 * and benchmarks GET (find-by-ID) and HEAD (exists-by-ID)
 * requests against it. Individual benchmarks can be disabled
 * via the {@code supports*()} methods on
 * {@link PTReadableBenchmarkSpec}.
 * </p>
 *
 * <p>
 * Concrete subclasses must be annotated with JMH annotations
 * ({@code @State}, {@code @Warmup}, {@code @Measurement},
 * {@code @Fork}, {@code @BenchmarkMode}, {@code @OutputTimeUnit})
 * and implement all {@link PTReadableBenchmarkSpec} methods.
 * </p>
 *
 * {@snippet :
 * @State(Scope.Benchmark)
 * @BenchmarkMode(Mode.Throughput)
 * @OutputTimeUnit(TimeUnit.SECONDS)
 * @Warmup(iterations = 3, time = 2)
 * @Measurement(iterations = 5, time = 2)
 * @Fork(1)
 * public class CompanyReadPT extends AbstractPTReadableBenchmark {
 *
 *     @Override
 *     protected Class<?> getApplicationClass() {
 *
 *         return MyApplication.class;
 *     }
 *
 *     @Override
 *     public String getBasePath() {
 *
 *         return "/api/companies";
 *     }
 *
 *     @Override
 *     public String getSeedJson() {
 *
 *         return "{\"name\":\"BenchCo\"}";
 *     }
 * }
 * }
 *
 * @author Malcolm Roz&eacute;
 * @see    PTReadableBenchmarkSpec
 * @see    AbstractSpringEndpointBenchmark
 * @since  0.9.0
 */
public abstract class AbstractPTReadableBenchmark extends AbstractSpringEndpointBenchmark
    implements PTReadableBenchmarkSpec {

    /**
     * The JMH shutdown timeout in seconds.
     */
    private static final String SHUTDOWN_TIMEOUT = "5";

    /**
     * The ID path segment of the seeded entity.
     */
    @Nullable
    private String existingIdPath;

    @Override
    protected void afterContextStarted(final ConfigurableApplicationContext ctx) {

        existingIdPath = seedEntity();

        if (filteredFindAllQuery() != null || aggregateQuery() != null || filteredCountQuery() != null) {

            seedQueryDataset();
        }
    }

    /**
     * Benchmarks a GET request for a single entity by ID.
     *
     * @param bh The JMH blackhole to consume results.
     */
    @Benchmark
    public void benchmarkFindById(final Blackhole bh) {

        if (!supportsFindById()) {

            return;
        }
        bh.consume(getClient().get()
            .uri(getBasePath() + "/" + getExistingIdPath())
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .returnResult());
    }

    /**
     * Benchmarks HEAD {basePath}/{id} to check entity existence
     * by ID. Uses the optimized {@code existsById} path instead
     * of fetching the full entity.
     *
     * @param bh The JMH blackhole to consume results.
     */
    @Benchmark
    public void benchmarkExistsById(final Blackhole bh) {

        if (!supportsExistsById()) {

            return;
        }
        bh.consume(getClient().head()
            .uri(getBasePath() + "/" + getExistingIdPath())
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .returnResult());
    }

    /**
     * Benchmarks the typed-record filter plus offset-pagination find-all read path.
     * Self-skips when {@link #filteredFindAllQuery()} returns {@code null}.
     *
     * @param bh The JMH blackhole to consume results.
     */
    @Benchmark
    public void benchmarkFilteredFindAll(final Blackhole bh) {

        final String query = filteredFindAllQuery();

        if (query == null) {

            return;
        }
        bh.consume(
            getClient().get().uri(getBasePath() + query).exchange().expectStatus().isOk().expectBody().returnResult());
    }

    /**
     * Benchmarks the grouped-aggregate read path. Self-skips when
     * {@link #aggregateQuery()} returns {@code null}.
     *
     * @param bh The JMH blackhole to consume results.
     */
    @Benchmark
    public void benchmarkAggregate(final Blackhole bh) {

        final String query = aggregateQuery();

        if (query == null) {

            return;
        }
        bh.consume(
            getClient().get().uri(getBasePath() + query).exchange().expectStatus().isOk().expectBody().returnResult());
    }

    /**
     * Benchmarks the filtered-count read path. Self-skips when
     * {@link #filteredCountQuery()} returns {@code null}.
     *
     * @param bh The JMH blackhole to consume results.
     */
    @Benchmark
    public void benchmarkFilteredCount(final Blackhole bh) {

        final String query = filteredCountQuery();

        if (query == null) {

            return;
        }
        bh.consume(
            getClient().get().uri(getBasePath() + query).exchange().expectStatus().isOk().expectBody().returnResult());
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
    @DisplayName("Run read-side endpoint benchmarks")
    void runBenchmarks() throws RunnerException, java.io.IOException {

        final String className = getClass().getSimpleName();
        final java.nio.file.Path resultFile = java.nio.file.Path.of("build/reports/jmh/" + className + ".json");
        final java.nio.file.Path parent = resultFile.getParent();

        if (parent != null) {

            java.nio.file.Files.createDirectories(parent);
        }
        final Options opt = new OptionsBuilder().include(className)
            .jvmArgsAppend("-Djmh.shutdownTimeout=" + SHUTDOWN_TIMEOUT,
                "-Djmh.shutdownTimeout.step=" + SHUTDOWN_TIMEOUT)
            .result(resultFile.toString())
            .resultFormat(ResultFormatType.JSON)
            .build();
        new Runner(opt).run();
    }

    /**
     * Seeds a single entity by POSTing to the base path and
     * extracting the ID from the {@code Location} response
     * header.
     *
     * @return The ID path segment of the created entity.
     */
    protected String seedEntity() {

        final URI location = getClient().post()
            .uri(getBasePath())
            .contentType(MediaType.APPLICATION_JSON)
            .body(getSeedJson())
            .exchange()
            .expectStatus()
            .isCreated()
            .expectBody()
            .returnResult()
            .getResponseHeaders()
            .getLocation();

        if (location == null) {

            throw new IllegalStateException("Location header missing from POST response");
        }
        final String path = location.getPath();
        return path.substring(path.lastIndexOf('/') + 1);
    }

    /**
     * Seeds a single row from a raw JSON body by POSTing it to the base path,
     * asserting only that the create succeeds. Used by a generated
     * {@link #seedQueryDataset()} to persist the varied rows the filter, aggregate
     * and count benchmarks match against.
     *
     * @param json the JSON request body for the row to create
     */
    protected void seedRow(final String json) {

        getClient().post()
            .uri(getBasePath())
            .contentType(MediaType.APPLICATION_JSON)
            .body(json)
            .exchange()
            .expectStatus()
            .isCreated();
    }

    /**
     * Returns the ID path segment of the seeded entity.
     *
     * @return The existing entity's ID path segment.
     */
    private String getExistingIdPath() {

        if (existingIdPath == null) {

            throw new IllegalStateException("No seeded entity — " + "afterContextStarted was not called");
        }
        return existingIdPath;
    }
}
