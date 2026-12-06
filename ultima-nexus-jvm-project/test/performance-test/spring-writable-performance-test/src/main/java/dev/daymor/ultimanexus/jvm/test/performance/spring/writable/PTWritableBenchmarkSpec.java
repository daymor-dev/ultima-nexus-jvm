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

import dev.daymor.ultimanexus.jvm.test.performance.spring.PTTestBase;

/**
 * Contract for write-side endpoint performance benchmarks.
 *
 * <p>
 * Defines the template methods that concrete write-side benchmark
 * classes must implement, including JSON bodies for POST, PUT,
 * and PATCH operations, and {@code supports*()} flags for
 * selectively disabling individual benchmarks.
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
 * @see    AbstractPTWritableBenchmark
 * @see    PTTestBase
 * @since  0.9.0
 */
public interface PTWritableBenchmarkSpec extends PTTestBase {

    /**
     * Returns JSON for creating a new entity via POST.
     *
     * @return A valid JSON string for saving an entity.
     */
    String getSaveJson();

    /**
     * Returns JSON for a full update (PUT) of the entity
     * identified by the given ID path segment.
     *
     * @param  idPath The ID path segment of the entity to update.
     * @return        A valid JSON string for updating an entity.
     */
    String getUpdateJson(String idPath);

    /**
     * Returns JSON for a partial update (PATCH) of the entity
     * identified by the given ID path segment.
     *
     * @param  idPath The ID path segment of the entity to patch.
     * @return        A valid JSON string for patching an entity.
     */
    String getPatchJson(String idPath);

    /**
     * Whether the save (POST) benchmark is enabled.
     * Override and return {@code false} to skip.
     *
     * @return {@code true} to run the benchmark (default).
     */
    default boolean supportsSave() {

        return true;
    }

    /**
     * Whether the update-by-ID (PUT) benchmark is enabled.
     * Override and return {@code false} to skip.
     *
     * @return {@code true} to run the benchmark (default).
     */
    default boolean supportsUpdateById() {

        return true;
    }

    /**
     * Whether the patch-by-ID (PATCH) benchmark is enabled.
     * Override and return {@code false} to skip.
     *
     * @return {@code true} to run the benchmark (default).
     */
    default boolean supportsPatchById() {

        return true;
    }

    /**
     * Whether the delete-by-ID (DELETE) benchmark is enabled.
     * Override and return {@code false} to skip.
     *
     * @return {@code true} to run the benchmark (default).
     */
    default boolean supportsDeleteById() {

        return true;
    }
}
