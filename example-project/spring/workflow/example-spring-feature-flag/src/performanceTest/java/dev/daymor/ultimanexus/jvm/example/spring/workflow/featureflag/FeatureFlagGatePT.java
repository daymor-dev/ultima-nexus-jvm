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

package dev.daymor.ultimanexus.jvm.example.spring.workflow.featureflag;

import java.util.concurrent.TimeUnit;

import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Fork;
import org.openjdk.jmh.annotations.Measurement;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.Warmup;
import org.openjdk.jmh.infra.Blackhole;

import dev.daymor.ultimanexus.jvm.test.performance.spring.AbstractSpringEndpointBenchmark;

/**
 * End-to-end JMH benchmark for the feature-flag gate.
 *
 * <p>
 * The gate is registered against every request path, so its cost is
 * paid by endpoints that are not gated at all. That is the number worth
 * watching, and it is what {@link #ungatedEndpoint(Blackhole)} measures:
 * an ungated read carries one annotation lookup on the resolved handler
 * and nothing else, so it should track an unguarded application closely.
 * </p>
 *
 * <p>
 * {@link #gatedEndpoint(Blackhole)} measures the closed path, which
 * short-circuits before the controller, the service, and the database.
 * A closed capability is therefore expected to be markedly cheaper than
 * the ungated read rather than more expensive — if it ever is not, the
 * gate is doing work it should not.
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
public class FeatureFlagGatePT extends AbstractSpringEndpointBenchmark {

    /** The base path of the flag-gated entity. */
    private static final String GATED_PATH = "/api/orders";

    /** The base path of the entity no flag governs. */
    private static final String OPEN_PATH = "/api/invoices";

    @Override
    protected Class<?> getApplicationClass() {

        return FeatureFlagExampleApplication.class;
    }

    @Override
    protected String[] getExtraApplicationArgs() {

        return new String[] {
            "--ultima-nexus.feature-flags.flags.new-checkout.enabled=false",
        };
    }

    /**
     * Measures a request the gate closes before any handler runs.
     *
     * @param blackhole consumes the response so it is not optimised away.
     */
    @Benchmark
    public void gatedEndpoint(final Blackhole blackhole) {

        blackhole.consume(getClient().get().uri(GATED_PATH).exchange().returnResult(String.class).getStatus());
    }

    /**
     * Measures the cost the always-registered gate adds to a request it
     * does not gate.
     *
     * @param blackhole consumes the response so it is not optimised away.
     */
    @Benchmark
    public void ungatedEndpoint(final Blackhole blackhole) {

        blackhole.consume(getClient().get().uri(OPEN_PATH).exchange().returnResult(String.class).getStatus());
    }
}
