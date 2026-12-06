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

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;

import dev.daymor.ultimanexus.jvm.test.functional.spring.client.HttpTestResult;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Functional test interface for HTTP {@code Cache-Control} headers
 * emitted by read endpoints of {@code @Cached} entities.
 *
 * <p>
 * Provides default tests covering:
 * </p>
 * <ul>
 * <li>Read endpoints of a cached resource carry a positive
 * {@code Cache-Control} value containing {@code max-age}.</li>
 * <li>Cached read responses include {@code Vary: Accept} (set
 * by the framework so content-negotiated representations
 * cache correctly).</li>
 * </ul>
 *
 * <p>
 * The exact policy ({@code public}, {@code private}, {@code no-store})
 * is determined by the entity's {@code @Cached.httpCacheControl}
 * value and the presence of {@code @Secured}, so the assertions
 * here only check for the presence of {@code max-age} rather than
 * an exact string match. Applications that want to assert the
 * exact value should write a project-specific test.
 * </p>
 *
 * {@snippet :
 * import org.springframework.boot.test.context.SpringBootTest;
 *
 * @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
 * class CompanyCacheFT implements FTCacheControlHeaderTest {
 *
 *     @Override
 *     public String getCachedEntityPath() {
 *
 *         return "/tags";
 *     }
 *
 *     @Override
 *     public String expectedCacheControlValue() {
 *
 *         return "max-age=600, public";
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTCacheTestBase
 * @since  0.9.0
 */
public interface FTCacheControlHeaderTest extends FTCacheTestBase {

    /** Marker substring required in a positive {@code Cache-Control} value. */
    String MAX_AGE_DIRECTIVE = "max-age=";

    /** Expected token for the {@code Vary} header on cached read endpoints. */
    String VARY_ACCEPT = "Accept";

    /**
     * Returns the exact {@code Cache-Control} value the cached resource's
     * read endpoints emit — the {@code max-age=<ttl>, <scope>} string the
     * codegen bakes from {@code @Cached.ttl()} and the resolved public /
     * private scope.
     *
     * @return The exact {@code Cache-Control} value.
     */
    String expectedCacheControlValue();

    @Test
    @DisplayName("GET on cached resource emits the exact resolved Cache-Control max-age and scope")
    default void shouldEmitExactCacheControlValueOnCachedFindAll() {

        final String expected = expectedCacheControlValue();

        // Act
        final HttpTestResult<byte[]> result = requestClient().get()
            .uri(getCachedEntityPath())
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .returnResult();

        // Assert
        final String cacheControl = result.getResponseHeaders().getFirst(HttpHeaders.CACHE_CONTROL);
        assertThat(cacheControl).as("exact Cache-Control on cached findAll").isEqualTo(expected);
    }

    @Test
    @DisplayName("GET on cached resource emits a Cache-Control header with max-age")
    default void shouldEmitMaxAgeCacheControlOnCachedFindAll() {

        // Act
        final HttpTestResult<byte[]> result = requestClient().get()
            .uri(getCachedEntityPath())
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .returnResult();

        // Assert
        final String cacheControl = result.getResponseHeaders().getFirst(HttpHeaders.CACHE_CONTROL);
        assertThat(cacheControl).as("Cache-Control on cached findAll").isNotNull().contains(MAX_AGE_DIRECTIVE);
    }

    @Test
    @DisplayName("GET on cached resource emits Vary: Accept")
    default void shouldEmitVaryAcceptOnCachedFindAll() {

        // Act
        final HttpTestResult<byte[]> result = requestClient().get()
            .uri(getCachedEntityPath())
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .returnResult();

        // Assert
        final String vary = result.getResponseHeaders().getFirst(HttpHeaders.VARY);
        assertThat(vary).as("Vary on cached findAll").isNotNull().contains(VARY_ACCEPT);
    }
}
