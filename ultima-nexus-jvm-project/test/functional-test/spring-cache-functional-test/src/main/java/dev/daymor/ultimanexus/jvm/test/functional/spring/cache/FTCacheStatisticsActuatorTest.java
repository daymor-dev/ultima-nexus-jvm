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

package dev.daymor.ultimanexus.jvm.test.functional.spring.cache;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;

import dev.daymor.ultimanexus.jvm.test.functional.spring.client.HttpTestResult;

/**
 * Functional test interface for the framework's
 * {@code /actuator/cachestats} actuator endpoint.
 *
 * <p>
 * Provides default tests covering:
 * </p>
 * <ul>
 * <li>The endpoint responds 200 and the body exposes a
 * {@code backends} map keyed by backend identifier
 * ({@code caffeine}, {@code redis}, {@code hybrid}).</li>
 * <li>The expected backend (supplied by
 * {@link #getExpectedBackendName()}) appears under
 * {@code backends.<name>}.</li>
 * <li>The per-backend selector
 * ({@code /actuator/cachestats/<name>}) responds 200.</li>
 * </ul>
 *
 * <p>
 * Concrete test classes implement {@link #getExpectedBackendName()}
 * to declare which backend their starter wires in. The framework's
 * standard backend identifiers are {@code "caffeine"},
 * {@code "redis"}, and {@code "hybrid"}.
 * </p>
 *
 * {@snippet :
 * import org.springframework.boot.test.context.SpringBootTest;
 *
 * @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
 * class CompanyCacheStatsFT implements FTCacheStatisticsActuatorTest {
 *
 *     @Override
 *     public String getExpectedBackendName() {
 *
 *         return "caffeine";
 *     }
 *
 *     // ... other template methods
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTCacheTestBase
 * @since  0.9.0
 */
public interface FTCacheStatisticsActuatorTest extends FTCacheTestBase {

    /** Actuator endpoint URI exposing per-backend cache statistics. */
    String CACHESTATS_URI = "/actuator/cachestats";

    /** JSON path to the {@code backends} map in the actuator response. */
    String BACKENDS_PATH = "$.backends";

    /**
     * Returns the backend identifier expected to appear under
     * {@code backends.<name>} in the actuator response. The
     * framework's built-in identifiers are {@code "caffeine"},
     * {@code "redis"}, and {@code "hybrid"}.
     *
     * @return The backend identifier (lowercase, no whitespace).
     */
    String getExpectedBackendName();

    /**
     * Skips the calling test when the {@code /actuator/cachestats}
     * endpoint is not exposed. Whether the endpoint is reachable is an
     * application configuration choice
     * ({@code management.endpoints.web.exposure.include}); a 404 means
     * the application chose not to expose it, which is not a framework
     * defect, so the suite stands down rather than failing.
     *
     * <p>
     * A single-page-application front-end (for example a Vaadin
     * production bundle) installs a catch-all handler that answers an
     * unmapped path with {@code 200} and its {@code index.html} rather
     * than {@code 404}. So the suite also stands down when the response
     * is not a JSON document — the framework endpoint always answers
     * JSON, and a non-JSON {@code 200} means the
     * request fell through to the front-end catch-all rather than the
     * exposed endpoint.
     * </p>
     */
    private void assumeCacheStatsExposed() {

        final HttpTestResult<byte[]> probe
            = requestClient().get().uri(CACHESTATS_URI).exchange().expectBody().returnResult();
        Assumptions.assumeFalse(probe.getStatus() == HttpStatus.NOT_FOUND,
            "/actuator/cachestats is not exposed — skipping cache-statistics assertions");
        final MediaType contentType = probe.getResponseHeaders().getContentType();
        // The actuator answers its own versioned application/vnd.spring-boot.actuator.v3+json, which is not
        // compatible with plain application/json; only a suffix wildcard matches both.
        final MediaType anyJson = MediaType.valueOf("application/*+json");
        Assumptions.assumeTrue(
            contentType != null
                && (contentType.isCompatibleWith(MediaType.APPLICATION_JSON) || contentType.isCompatibleWith(anyJson)),
            "/actuator/cachestats answered a non-JSON body (front-end catch-all) — skipping");
    }

    @Test
    @DisplayName("GET /actuator/cachestats returns 200 with a backends map")
    default void shouldExposeBackendsMapOnCacheStatsEndpoint() {

        assumeCacheStatsExposed();

        // Act / Assert
        requestClient().get()
            .uri(CACHESTATS_URI)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(BACKENDS_PATH)
            .exists();
    }

    @Test
    @DisplayName("GET /actuator/cachestats includes the expected backend section")
    default void shouldExposeExpectedBackendSectionOnCacheStatsEndpoint() {

        assumeCacheStatsExposed();

        // Act / Assert
        requestClient().get()
            .uri(CACHESTATS_URI)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(BACKENDS_PATH + "." + getExpectedBackendName())
            .exists();
    }

    @Test
    @DisplayName("GET /actuator/cachestats/{backend} returns 200")
    default void shouldRespondPerBackendSelectorOnCacheStatsEndpoint() {

        assumeCacheStatsExposed();

        // Act / Assert
        requestClient().get().uri(CACHESTATS_URI + "/" + getExpectedBackendName()).exchange().expectStatus().isOk();
    }
}
