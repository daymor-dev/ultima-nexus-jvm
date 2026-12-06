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

package dev.daymor.ultimanexus.jvm.test.functional.spring.openapi;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.test.functional.spring.FTTestBase;
import dev.daymor.ultimanexus.jvm.test.functional.spring.client.HttpTestResult;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Functional test interface verifying the RFC 9745 / 8594 / 8288
 * deprecation header triplet on endpoints decorated with
 * {@code @DeprecatedApi} (or whose entity carries
 * {@code @ApiMeta.deprecatedSince}).
 *
 * <p>
 * Provides default tests covering:
 * </p>
 * <ul>
 * <li>{@code Deprecation} header is present (RFC 9745
 * sf-date format, {@code @<unix-time>}).</li>
 * <li>{@code Sunset} header is present (RFC 8594
 * IMF-fixdate format).</li>
 * <li>{@code Link} header is present and contains
 * {@code rel="successor-version"} (RFC 8288).</li>
 * </ul>
 *
 * <p>
 * The exact values depend on the annotation arguments supplied
 * by the application, so the default suite only checks for
 * header presence and the {@code rel="successor-version"} token
 * on the {@code Link} value.
 * </p>
 *
 * {@snippet :
 * import org.springframework.boot.test.context.SpringBootTest;
 *
 * @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
 * class TagDeprecationHeadersFT implements FTOpenApiDeprecationHeadersTest {
 *
 *     @Override
 *     public String getDeprecatedEndpointPath() {
 *
 *         return "/tags";
 *     }
 *
 *     // ... other template methods
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTTestBase
 * @since  0.9.0
 */
public interface FTOpenApiDeprecationHeadersTest extends FTTestBase {

    /** Wire-level header name carrying the RFC 9745 deprecation sf-date. */
    String DEPRECATION_HEADER = "Deprecation";

    /** Wire-level header name carrying the RFC 8594 sunset IMF-fixdate. */
    String SUNSET_HEADER = "Sunset";

    /** Wire-level header name carrying the RFC 8288 link relation. */
    String LINK_HEADER = "Link";

    /** Expected relation token in the {@code Link} header. */
    String SUCCESSOR_VERSION_REL = "rel=\"successor-version\"";

    /**
     * Returns the path of an endpoint that is decorated with
     * {@code @DeprecatedApi} (or whose entity carries
     * {@code @ApiMeta.deprecatedSince}).
     *
     * @return The path of a deprecated endpoint.
     */
    String getDeprecatedEndpointPath();

    @Test
    @DisplayName("GET on deprecated endpoint emits Deprecation, Sunset and Link headers")
    default void shouldEmitDeprecationSunsetAndLinkHeadersOnDeprecatedEndpoint() {

        // Act
        final HttpTestResult<byte[]> result = requestClient().get()
            .uri(getDeprecatedEndpointPath())
            .exchange()
            .expectStatus()
            .is2xxSuccessful()
            .expectBody()
            .returnResult();

        // Assert
        final String deprecation = result.getResponseHeaders().getFirst(DEPRECATION_HEADER);
        final String sunset = result.getResponseHeaders().getFirst(SUNSET_HEADER);
        final String link = result.getResponseHeaders().getFirst(LINK_HEADER);
        assertThat(deprecation).as("Deprecation header").isNotBlank();
        assertThat(sunset).as("Sunset header").isNotBlank();
        assertThat(link).as("Link header").isNotBlank().contains(SUCCESSOR_VERSION_REL);
    }
}
