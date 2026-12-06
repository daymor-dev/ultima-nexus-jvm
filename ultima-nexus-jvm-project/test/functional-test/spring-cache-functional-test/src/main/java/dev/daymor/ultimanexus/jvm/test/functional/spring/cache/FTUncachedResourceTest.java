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

import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;

import dev.daymor.ultimanexus.jvm.test.functional.spring.FTTestBase;
import dev.daymor.ultimanexus.jvm.test.functional.spring.client.HttpTestResult;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The read endpoint of a resource that opts into no HTTP caching grants no freshness lifetime.
 *
 * <p>
 * The generator mixes this suite in for every entity with a collection endpoint whose controller emits no
 * positive {@code Cache-Control} header: an entity without {@code @Cached}, and one whose cache stays on the service
 * tier. The suite requests the entity's own collection, so it needs no second resource to compare against.
 * </p>
 *
 * {@snippet :
 * import org.springframework.boot.test.context.SpringBootTest;
 *
 * @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
 * class CompanyFT implements FTUncachedResourceTest {
 *
 *     @Override
 *     public String getBasePath() {
 *
 *         return "/companies";
 *     }
 *
 *     // ... other template methods
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTCacheControlHeaderTest
 * @since  0.9.0
 */
public interface FTUncachedResourceTest extends FTTestBase {

    /** A freshness lifetime a cache may serve the response for without asking the origin. */
    Pattern FRESHNESS_LIFETIME = Pattern.compile("(?:^|[\\s,])(?:s-)?max-age=(\\d+)");

    /** The directive that lets any cache, shared ones included, store the response. */
    String PUBLIC_DIRECTIVE = "public";

    @Test
    @DisplayName("GET on uncached resource allows no cache to reuse the response without revalidating")
    default void shouldAllowNoCacheToReuseUncachedFindAll() {

        // Act
        final HttpTestResult<byte[]> result
            = requestClient().get().uri(getBasePath()).exchange().expectStatus().isOk().expectBody().returnResult();

        // Assert: RFC 9111 - a response with no explicit freshness is not reusable without validation, and
        // max-age=0 (what Spring Security stamps on every secured response) means the same; only a positive
        // lifetime or public caching would be a caching policy the entity never declared.
        final String cacheControl = result.getResponseHeaders().getFirst(HttpHeaders.CACHE_CONTROL);
        final String header = Objects.toString(cacheControl, "");
        final Matcher lifetime = FRESHNESS_LIFETIME.matcher(header);
        boolean positiveLifetime = false;

        while (lifetime.find()) {

            positiveLifetime |= Long.parseLong(lifetime.group(1)) > 0;
        }
        assertThat(positiveLifetime).as("Cache-Control '%s' of an uncached findAll must grant no freshness", header)
            .isFalse();
        assertThat(header).as("Cache-Control of an uncached findAll must not make it publicly cacheable")
            .doesNotContain(PUBLIC_DIRECTIVE);
    }
}
