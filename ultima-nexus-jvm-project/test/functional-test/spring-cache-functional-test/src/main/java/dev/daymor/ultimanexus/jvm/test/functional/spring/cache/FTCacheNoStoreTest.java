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
 * The read endpoint of a resource declared {@code @Cached(httpCachePolicy = NO_STORE)} forbids every cache.
 *
 * <p>
 * RFC 9111 {@code no-store} tells a cache not to keep any part of the response. The generator mixes this suite
 * in, instead of {@link FTCacheControlHeaderTest}, for a cached entity whose HTTP policy suppresses caching, since
 * that entity has no {@code max-age} to assert.
 * </p>
 *
 * {@snippet :
 * import org.springframework.boot.test.context.SpringBootTest;
 *
 * @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
 * class AccountCacheFT implements FTCacheNoStoreTest {
 *
 *     @Override
 *     public String getCachedEntityPath() {
 *
 *         return "/accounts";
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
public interface FTCacheNoStoreTest extends FTCacheTestBase {

    /** The RFC 9111 directive forbidding any cache to store the response. */
    String NO_STORE_DIRECTIVE = "no-store";

    @Test
    @DisplayName("GET on a no-store resource emits Cache-Control: no-store")
    default void shouldEmitNoStoreCacheControlOnFindAll() {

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
        assertThat(cacheControl).as("Cache-Control on no-store findAll").isNotNull().contains(NO_STORE_DIRECTIVE);
    }
}
