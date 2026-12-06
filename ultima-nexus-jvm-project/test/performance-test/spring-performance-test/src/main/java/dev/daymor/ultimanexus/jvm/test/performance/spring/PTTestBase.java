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

package dev.daymor.ultimanexus.jvm.test.performance.spring;

/**
 * Base interface defining shared template methods for Spring
 * endpoint performance benchmarks.
 *
 * <p>
 * Centralizes the common methods ({@link #getBasePath()}) that
 * are shared across readable and writable benchmark specs.
 * </p>
 *
 * {@snippet :
 * public class MyEndpointPT extends AbstractPTReadableBenchmark {
 *
 *     @Override
 *     public String getBasePath() {
 *
 *         return "/api/items";
 *     }
 * }
 * }
 *
 * @author Malcolm Roz&eacute;
 * @see    AbstractSpringEndpointBenchmark
 * @since  0.9.0
 */
public interface PTTestBase {

    /**
     * Returns the base path for the endpoints under test
     * (e.g. {@code "/api/companies"}).
     *
     * @return The base URL path including servlet context path.
     */
    String getBasePath();
}
