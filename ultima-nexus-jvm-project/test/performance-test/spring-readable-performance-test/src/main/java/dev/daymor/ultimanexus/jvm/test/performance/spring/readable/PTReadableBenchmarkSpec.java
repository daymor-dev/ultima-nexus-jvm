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

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.test.performance.spring.PTTestBase;

/**
 * Contract for read-side endpoint performance benchmarks.
 *
 * <p>
 * Defines the template methods that concrete read-side benchmark
 * classes must implement, including a JSON body for seeding an
 * entity via POST before running GET/HEAD benchmarks, and
 * {@code supports*()} flags for selectively disabling individual
 * benchmarks.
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
 * @see    AbstractPTReadableBenchmark
 * @see    PTTestBase
 * @since  0.9.0
 */
public interface PTReadableBenchmarkSpec extends PTTestBase {

    /**
     * Returns JSON for seeding an entity via POST before
     * read benchmarks. This is used for setup, not benchmarked.
     *
     * @return A valid JSON string for creating an entity.
     */
    String getSeedJson();

    /**
     * Whether the find-by-ID benchmark is enabled.
     * Override and return {@code false} to skip.
     *
     * @return {@code true} to run the benchmark (default).
     */
    default boolean supportsFindById() {

        return true;
    }

    /**
     * Whether the exists-by-ID benchmark is enabled.
     * Override and return {@code false} to skip.
     *
     * @return {@code true} to run the benchmark (default).
     */
    default boolean supportsExistsById() {

        return true;
    }

    /**
     * Returns the query string appended to the base path for the filtered,
     * paginated find-all benchmark (for example
     * {@code ?nameStartsWith=Bench&page=1&size=20}), or {@code null} to skip it.
     *
     * <p>
     * A queryable entity overrides this to benchmark its typed-record filter plus
     * offset-pagination read path. When it returns a non-{@code null} value,
     * {@link #seedQueryDataset()} is invoked once before the benchmarks run so the
     * filtered query has rows to match.
     * </p>
     *
     * @return the filtered find-all query string, or {@code null} to skip
     */
    @Nullable
    default String filteredFindAllQuery() {

        return null;
    }

    /**
     * Returns the sub-path plus query string for the grouped-aggregate benchmark
     * (for example {@code /aggregate?aggregate=count()&groupBy=status}), or
     * {@code null} to skip it.
     *
     * @return the aggregate sub-path and query string, or {@code null} to skip
     */
    @Nullable
    default String aggregateQuery() {

        return null;
    }

    /**
     * Returns the sub-path plus query string for the filtered-count benchmark (for
     * example {@code /count?nameStartsWith=Bench}), or {@code null} to skip it.
     *
     * @return the filtered-count sub-path and query string, or {@code null} to skip
     */
    @Nullable
    default String filteredCountQuery() {

        return null;
    }

    /**
     * Seeds the multi-row dataset the query benchmarks match against. Invoked once
     * after the context starts when any query benchmark is active. The default
     * seeds nothing — a benchmark whose query hook returns {@code null} needs no
     * dataset.
     */
    default void seedQueryDataset() {

        // no-op by default
    }
}
