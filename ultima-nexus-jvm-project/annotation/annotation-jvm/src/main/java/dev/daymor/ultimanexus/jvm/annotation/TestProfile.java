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

package dev.daymor.ultimanexus.jvm.annotation;

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Nested tuning annotation for {@link GenerateTests}. Never used
 * standalone — {@link Target @Target} is empty.
 *
 * <p>
 * Carries the test-suite settings the generator stamps on every
 * generated test class: JUnit 5 tags (for selective execution),
 * Spring {@code @ActiveProfiles}, the parallel-execution opt-in
 * flag, the Testcontainers {@code withReuse} flag, and JMH benchmark
 * counts when the parent {@link GenerateTests#performance()} is
 * enabled.
 * </p>
 *
 * <p>
 * The defaults intentionally match how the framework runs its own
 * {@code ./gradlew allTest} so generated classes behave identically
 * to hand-written tests. Override on a per-entity basis only when
 * the entity has constraints the defaults cannot honour (e.g.,
 * an entity that mutates a shared schema cannot run in parallel —
 * leave {@link #parallel()} {@code false}).
 * </p>
 *
 * {@snippet :
 * @GenerateStack
 * @GenerateTests(profile = @TestProfile(junitTags = {
 *     "fast", "smoke"
 * }, activeProfiles = "test", parallel = true, reuseTestcontainer = true))
 * public record Company(@Nullable UUID id, String name) {}
 * }
 *
 * @author Malcolm Rozé
 * @see    GenerateTests
 * @since  0.9.0
 */
@Target({})
@Retention(RetentionPolicy.CLASS)
public @interface TestProfile {

    /**
     * JUnit 5 tags applied to every generated test method
     * (for example {@code "fast"}, {@code "slow"}). Empty by
     * default — no tag is added. Useful for filtering with
     * {@code ./gradlew test --tests ... -PjunitTags=fast}.
     *
     * @return the JUnit tags (default empty array)
     */
    String[] junitTags() default {};

    /**
     * Spring profiles activated on every generated test class via
     * {@code @ActiveProfiles}. Defaults to {@code "test"} once a
     * {@code @TestProfile} is declared — on the entity's
     * {@code @GenerateTests} or on its application's — so an
     * {@code application-test.properties} beside the test sources is
     * picked up. When no {@code @TestProfile} is declared anywhere, no
     * {@code @ActiveProfiles} is stamped, so a profile activated outside
     * the test ({@code spring.profiles.active}) stays in force. Set it to
     * an empty array to stamp none even when a profile is declared.
     *
     * @return the Spring active profiles (default {@code "test"})
     */
    String[] activeProfiles() default {
        "test"
    };

    /**
     * Whether generated tests are eligible for JUnit 5 parallel
     * execution. Off by default — Testcontainers backed by a shared
     * schema rarely tolerates parallel FT runs without per-test
     * isolation. Unit and integration suites can safely opt in.
     *
     * @return {@code true} to allow parallel execution (default
     *         {@code false})
     */
    boolean parallel() default false;

    /**
     * Whether to reuse the Testcontainers Postgres instance across
     * the suite ({@code .withReuse(true)}). Requires
     * {@code testcontainers.reuse.enable=true} in
     * {@code ~/.testcontainers.properties}. Saves ~3 seconds per FT
     * class when enabled.
     *
     * @return {@code true} to reuse the container (default
     *         {@code true})
     */
    boolean reuseTestcontainer() default true;

    /**
     * JMH fork count for generated performance tests. Default
     * {@code 1} — sufficient for relative regression detection in
     * CI. Increase for absolute throughput numbers.
     *
     * @return the JMH fork count (default {@code 1})
     */
    int jmhForks() default 1;

    /**
     * JMH warmup iteration count for generated performance tests.
     *
     * @return the warmup iteration count (default {@code 3})
     */
    int jmhWarmupIterations() default 3;

    /**
     * JMH measurement iteration count for generated performance
     * tests.
     *
     * @return the measurement iteration count (default {@code 5})
     */
    int jmhMeasurementIterations() default 5;
}
