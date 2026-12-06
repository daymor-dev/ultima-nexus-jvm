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

package dev.daymor.ultimanexus.jvm.example.spring.crud.application;

import java.util.concurrent.TimeUnit;

import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Fork;
import org.openjdk.jmh.annotations.Measurement;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.Warmup;

import dev.daymor.ultimanexus.jvm.test.performance.spring.writable.AbstractPTWritableBenchmark;

/**
 * End-to-end JMH performance benchmark for company write
 * endpoints.
 *
 * <p>
 * Benchmarks the full HTTP stack for POST (save), PUT
 * (update-by-ID), PATCH (patch-by-ID), and DELETE
 * (delete-by-ID) requests: HTTP request, controller,
 * input adapter, service, repository, PostgreSQL database, and
 * response. Uses Testcontainers for a real PostgreSQL instance
 * and JMH for accurate throughput measurement.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@State(Scope.Benchmark)
@BenchmarkMode(Mode.Throughput)
@OutputTimeUnit(TimeUnit.SECONDS)
@Warmup(iterations = 3, time = 2)
@Measurement(iterations = 5, time = 2)
@Fork(1)
public class CompanyWritablePT extends AbstractPTWritableBenchmark {

    /** Base path for company endpoints, under the framework's {@code /api} REST prefix. */
    private static final String BASE_PATH = "/api/companies";

    /** JSON key prefix for id field. */
    private static final String ID_PREFIX = "{\"id\":\"";

    @Override
    protected Class<?> getApplicationClass() {

        return SpringRestApiApplication.class;
    }

    @Override
    public String getBasePath() {

        return BASE_PATH;
    }

    @Override
    public String getSaveJson() {

        return "{\"name\":\"BenchCo\",\"status\":\"ACTIVE\"}";
    }

    @Override
    public String getUpdateJson(final String idPath) {

        return ID_PREFIX + idPath + "\",\"name\":\"UpdatedCo\",\"status\":\"ACTIVE\",\"version\":0}";
    }

    @Override
    public String getPatchJson(final String idPath) {

        return ID_PREFIX + idPath + "\",\"name\":\"PatchedCo\"}";
    }

    /**
     * Disables the PATCH benchmark — this hand-written example does not
     * expose a PATCH endpoint (no {@code @Patch}-driven controller is
     * generated, and the hand-written {@code CompanyController} only
     * implements save / findById / existsById / updateById /
     * deleteById).
     *
     * @return Always {@code false}.
     */
    @Override
    public boolean supportsPatchById() {

        return false;
    }
}
