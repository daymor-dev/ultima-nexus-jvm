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

package dev.daymor.ultimanexus.jvm.test.performance.spring.writable;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.infra.Blackhole;
import org.openjdk.jmh.results.format.ResultFormatType;
import org.openjdk.jmh.runner.Runner;
import org.openjdk.jmh.runner.RunnerException;
import org.openjdk.jmh.runner.options.Options;
import org.openjdk.jmh.runner.options.OptionsBuilder;
import org.springframework.http.MediaType;

import dev.daymor.ultimanexus.jvm.test.performance.spring.AbstractSpringEndpointBenchmark;

/**
 * Abstract JMH benchmark for write-side Spring REST endpoints.
 *
 * <p>
 * Benchmarks POST (save), PUT (update-by-ID), PATCH (patch-by-ID),
 * and DELETE (delete-by-ID) requests. Individual benchmarks can be
 * disabled via the {@code supports*()} methods on
 * {@link PTWritableBenchmarkSpec}.
 * </p>
 *
 * <p>
 * PUT, PATCH, and DELETE benchmarks each seed a fresh entity per
 * invocation so each request hits a pristine target. This keeps
 * optimistic-locking semantics deterministic when entities carry
 * a {@code @Version} field — the seeded entity always starts at
 * version 0, matching what a fresh PUT/PATCH body would assume.
 * PATCH bodies are sent with the
 * {@code application/merge-patch+json} content type (RFC 7396).
 * </p>
 *
 * <p>
 * Concrete subclasses must be annotated with JMH annotations
 * ({@code @State}, {@code @Warmup}, {@code @Measurement},
 * {@code @Fork}, {@code @BenchmarkMode}, {@code @OutputTimeUnit})
 * and implement all {@link PTWritableBenchmarkSpec} methods.
 * </p>
 *
 * {@snippet :
 * @State(Scope.Benchmark)
 * @BenchmarkMode(Mode.Throughput)
 * @OutputTimeUnit(TimeUnit.SECONDS)
 * @Warmup(iterations = 3, time = 2)
 * @Measurement(iterations = 5, time = 2)
 * @Fork(1)
 * public class CompanyWritePT extends AbstractPTWritableBenchmark {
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
 *     public String getSaveJson() {
 *
 *         return "{\"name\":\"BenchCo\"}";
 *     }
 *
 *     @Override
 *     public String getUpdateJson(String idPath) {
 *
 *         return "{\"id\":\"" + idPath + "\",\"name\":\"Updated\"}";
 *     }
 *
 *     @Override
 *     public String getPatchJson(String idPath) {
 *
 *         return "{\"id\":\"" + idPath + "\",\"name\":\"Patched\"}";
 *     }
 * }
 * }
 *
 * @author Malcolm Roz&eacute;
 * @see    PTWritableBenchmarkSpec
 * @see    AbstractSpringEndpointBenchmark
 * @since  0.9.0
 */
public abstract class AbstractPTWritableBenchmark extends AbstractSpringEndpointBenchmark
    implements PTWritableBenchmarkSpec {

    /**
     * The JMH shutdown timeout in seconds.
     */
    private static final String SHUTDOWN_TIMEOUT = "5";

    /** Media type for the RFC 7396 JSON Merge Patch wire format. */
    private static final MediaType APPLICATION_MERGE_PATCH_JSON = MediaType.valueOf("application/merge-patch+json");

    /**
     * Benchmarks a POST request to create a new entity.
     *
     * @param bh The JMH blackhole to consume results.
     */
    @Benchmark
    public void benchmarkSave(final Blackhole bh) {

        if (!supportsSave()) {

            return;
        }
        bh.consume(getClient().post()
            .uri(getBasePath())
            .contentType(MediaType.APPLICATION_JSON)
            .body(getSaveJson())
            .exchange()
            .expectStatus()
            .isCreated()
            .expectBody()
            .returnResult());
    }

    /**
     * Benchmarks a PUT request to fully update an entity by ID.
     * Seeds a fresh entity per invocation so each request hits a
     * pristine target — this keeps optimistic-locking semantics
     * deterministic (the seeded entity always starts at version 0).
     *
     * @param bh The JMH blackhole to consume results.
     */
    @Benchmark
    public void benchmarkUpdateById(final Blackhole bh) {

        if (!supportsUpdateById()) {

            return;
        }
        final String idPath = seedEntity();
        bh.consume(getClient().put()
            .uri(getBasePath() + "/" + idPath)
            .contentType(MediaType.APPLICATION_JSON)
            .body(getUpdateJson(idPath))
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .returnResult());
    }

    /**
     * Benchmarks a PATCH request to partially update an entity
     * by ID. Seeds a fresh entity per invocation (see
     * {@link #benchmarkUpdateById(Blackhole)}) and sends an
     * RFC 7396 JSON Merge Patch body.
     *
     * @param bh The JMH blackhole to consume results.
     */
    @Benchmark
    public void benchmarkPatchById(final Blackhole bh) {

        if (!supportsPatchById()) {

            return;
        }
        final String idPath = seedEntity();
        bh.consume(getClient().patch()
            .uri(getBasePath() + "/" + idPath)
            .contentType(APPLICATION_MERGE_PATCH_JSON)
            .body(getPatchJson(idPath))
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .returnResult());
    }

    /**
     * Benchmarks a DELETE request to remove an entity by ID.
     * Seeds a fresh entity per invocation to ensure the target
     * exists.
     *
     * @param bh The JMH blackhole to consume results.
     */
    @Benchmark
    public void benchmarkDeleteById(final Blackhole bh) {

        if (!supportsDeleteById()) {

            return;
        }
        final String id = seedEntity();
        bh.consume(getClient().delete()
            .uri(getBasePath() + "/" + id)
            .exchange()
            .expectStatus()
            .isNoContent()
            .expectBody()
            .returnResult());
    }

    /**
     * JUnit entry point that runs all JMH benchmarks in this
     * class via JMH's {@link Runner}.
     *
     * @throws RunnerException If the benchmark run fails.
     * @throws IOException     If the result directory cannot be created.
     */
    @Test
    @DisplayName("Run write-side endpoint benchmarks")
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
            .body(getSaveJson())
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
}
