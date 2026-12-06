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

package dev.daymor.ultimanexus.jvm.example.spring.workflow.resilience;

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
 * End-to-end JMH benchmark for the inbound-resilience gate.
 *
 * <p>
 * A bounded call pays one semaphore acquire and release around the
 * service invocation, so the question worth answering is what that costs
 * when the bound is wide enough that nobody ever waits.
 * {@link #boundedEndpoint(Blackhole)} measures exactly that: the policy
 * is configured well above the benchmark's concurrency, so every call is
 * admitted immediately and the number reflects the guard's overhead
 * rather than contention.
 * </p>
 *
 * <p>
 * {@link #unboundedEndpoint(Blackhole)} is the baseline. Its service
 * carries no policy, so it resolves to an inert one and the proxy is a
 * straight pass-through. The gap between the two benchmarks is the true
 * price of bounding a capability, and it should be small — if it is not,
 * the guard is doing work on the admitted path that it should not.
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
public class ResilienceGatePT extends AbstractSpringEndpointBenchmark {

    /** The base path of the policy-bounded entity. */
    private static final String BOUNDED_PATH = "/api/reservations";

    /** The base path of the entity no policy governs. */
    private static final String OPEN_PATH = "/api/ledgers";

    @Override
    protected Class<?> getApplicationClass() {

        return ResilienceExampleApplication.class;
    }

    @Override
    protected String[] getExtraApplicationArgs() {

        return new String[] {
            "--ultima-nexus.resilience.policy.checkout.max-concurrent=512",
            "--ultima-nexus.resilience.policy.checkout.acquire-timeout=5s",
        };
    }

    /**
     * Measures a call that the bound admits without waiting, so the
     * result is the guard's own overhead.
     *
     * @param blackhole consumes the response so it is not optimised away.
     */
    @Benchmark
    public void boundedEndpoint(final Blackhole blackhole) {

        blackhole.consume(getClient().get().uri(BOUNDED_PATH).exchange().returnResult(String.class).getStatus());
    }

    /**
     * Measures the same read on a service no policy bounds, as the
     * baseline the bounded benchmark is compared against.
     *
     * @param blackhole consumes the response so it is not optimised away.
     */
    @Benchmark
    public void unboundedEndpoint(final Blackhole blackhole) {

        blackhole.consume(getClient().get().uri(OPEN_PATH).exchange().returnResult(String.class).getStatus());
    }
}
