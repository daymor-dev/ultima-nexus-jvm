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

package dev.daymor.ultimanexus.jvm.test.performance.spring.action;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.openjdk.jmh.infra.Blackhole;
import org.openjdk.jmh.results.format.ResultFormatType;
import org.openjdk.jmh.runner.Runner;
import org.openjdk.jmh.runner.RunnerException;
import org.openjdk.jmh.runner.options.Options;
import org.openjdk.jmh.runner.options.OptionsBuilder;
import org.springframework.http.MediaType;

import dev.daymor.ultimanexus.jvm.test.performance.spring.AbstractSpringEndpointBenchmark;
import dev.daymor.ultimanexus.jvm.test.performance.spring.PTTestBase;

/**
 * Abstract JMH benchmark for business-action Spring REST endpoints.
 *
 * <p>
 * Each {@code @Action}-woven endpoint is a {@code POST} on the
 * generated CRUD controller. A target-operating action (one that
 * mutates or reads a single entity) is benchmarked at
 * {@code POST {basePath}/{id}/{segment}} against a freshly seeded
 * entity, so optimistic-locking semantics stay deterministic (the
 * seed always starts at version 0). A collection-level action is
 * benchmarked at {@code POST {basePath}/{segment}} with no seed.
 * </p>
 *
 * <p>
 * Concrete subclasses must be annotated with the JMH annotations
 * ({@code @State}, {@code @Warmup}, {@code @Measurement},
 * {@code @Fork}, {@code @BenchmarkMode}, {@code @OutputTimeUnit}),
 * implement {@link #getApplicationClass()}, {@link #getBasePath()}
 * and {@link #getSeedJson()}, and declare one {@code @Benchmark}
 * method per action that delegates to
 * {@link #invokeTargetAction(String, String, Blackhole)} or
 * {@link #invokeCollectionAction(String, String, Blackhole)}.
 * </p>
 *
 * {@snippet :
 * @State(Scope.Benchmark)
 * @BenchmarkMode(Mode.Throughput)
 * @OutputTimeUnit(TimeUnit.SECONDS)
 * @Warmup(iterations = 3, time = 2)
 * @Measurement(iterations = 5, time = 2)
 * @Fork(1)
 * public class CompanyActionPT extends AbstractPTActionBenchmark {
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
 *
 *     @Benchmark
 *     public void benchmarkRename(final Blackhole bh) {
 *
 *         invokeTargetAction("rename", "{\"newName\":\"Sample\"}", bh);
 *     }
 * }
 * }
 *
 * @author Malcolm Roz&eacute;
 * @see    AbstractSpringEndpointBenchmark
 * @since  0.9.0
 */
public abstract class AbstractPTActionBenchmark extends AbstractSpringEndpointBenchmark implements PTTestBase {

    /** The JMH shutdown timeout in seconds. */
    private static final String SHUTDOWN_TIMEOUT = "5";

    /**
     * Returns the JSON body that seeds a target entity for a
     * target-operating action benchmark.
     *
     * @return the seed-entity JSON body.
     */
    public abstract String getSeedJson();

    /**
     * Benchmarks a target-operating action: seeds a fresh entity and
     * POSTs the action against {@code {basePath}/{id}/{segment}}.
     *
     * @param segment the action path segment.
     * @param body    the JSON request body, or {@code null} when the
     *                action takes no command payload.
     * @param bh      the JMH blackhole to consume results.
     */
    protected void invokeTargetAction(final String segment, @Nullable final String body, final Blackhole bh) {

        final String idPath = seedEntity();
        bh.consume(perform(getBasePath() + "/" + idPath + "/" + segment, body));
    }

    /**
     * Benchmarks a collection-level action: POSTs the action against
     * {@code {basePath}/{segment}} with no seeded target.
     *
     * @param segment the action path segment.
     * @param body    the JSON request body, or {@code null} when the
     *                action takes no command payload.
     * @param bh      the JMH blackhole to consume results.
     */
    protected void invokeCollectionAction(final String segment, @Nullable final String body, final Blackhole bh) {

        bh.consume(perform(getBasePath() + "/" + segment, body));
    }

    private Object perform(final String uri, @Nullable final String body) {

        if (body == null) {

            return getClient().post().uri(uri).exchange().expectBody().returnResult();
        }
        return getClient().post()
            .uri(uri)
            .contentType(MediaType.APPLICATION_JSON)
            .body(body)
            .exchange()
            .expectBody()
            .returnResult();
    }

    /**
     * Seeds a single entity by POSTing to the base path and
     * extracting the ID from the {@code Location} response header.
     *
     * @return the ID path segment of the created entity.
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
     * JUnit entry point that runs all JMH benchmarks in this class
     * via JMH's {@link Runner}.
     *
     * @throws RunnerException if the benchmark run fails.
     * @throws IOException     if the result directory cannot be created.
     */
    @Test
    @DisplayName("Run business-action endpoint benchmarks")
    void runBenchmarks() throws RunnerException, IOException {

        final String className = getClass().getSimpleName();
        final Path resultFile = Path.of("build/reports/jmh/" + className + ".json");
        final Path parent = resultFile.getParent();

        if (parent != null) {

            Files.createDirectories(parent);
        }
        final Options opt = new OptionsBuilder().include(className)
            .jvmArgsAppend("-Djmh.shutdownTimeout=" + SHUTDOWN_TIMEOUT,
                "-Djmh.shutdownTimeout.step=" + SHUTDOWN_TIMEOUT)
            .result(resultFile.toString())
            .resultFormat(ResultFormatType.JSON)
            .build();
        new Runner(opt).run();
        Assertions.assertTrue(Files.exists(resultFile), "JMH result file was not written");
    }
}
