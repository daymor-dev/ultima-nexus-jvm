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

package dev.daymor.ultimanexus.jvm.configuration.spring.cors;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit test proving the {@link CorsProperties} compact constructor
 * applies the framework defaults for absent fields and defensively
 * copies the bound lists.
 *
 * @author Malcolm Rozé
 */
class CorsPropertiesTest {

    /** Sample allowed origin. */
    private static final String ORIGIN = "https://app.example.com";

    /** Sample exposed-header value reused across assertions. */
    private static final String ETAG = "ETag";

    /** Sample custom request header. */
    private static final String CUSTOM_HEADER = "X-Custom";

    /** Arbitrary non-default preflight max-age. */
    private static final long CUSTOM_MAX_AGE = 60L;

    /** Expected default allowed-methods list. */
    private static final List<String> DEFAULT_METHODS = List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS");

    /** Expected default exposed-headers list. */
    private static final List<String> DEFAULT_EXPOSED = List.of("Location", ETAG, "Last-Modified");

    @Test
    void shouldApplyDefaultsWhenFieldsAbsent() {

        final CorsProperties properties = new CorsProperties(true, null, null, null, null, false, 0L);

        assertThat(properties.allowedOrigins()).isEmpty();
        assertThat(properties.allowedMethods()).isEqualTo(DEFAULT_METHODS);
        assertThat(properties.allowedHeaders()).containsExactly(CorsProperties.WILDCARD);
        assertThat(properties.exposedHeaders()).isEqualTo(DEFAULT_EXPOSED);
        assertThat(properties.allowCredentials()).isFalse();
        assertThat(properties.maxAgeSeconds()).isEqualTo(CorsProperties.DEFAULT_MAX_AGE_SECONDS);
    }

    @Test
    void shouldKeepProvidedValuesWhenPresent() {

        final CorsProperties properties = new CorsProperties(true, List.of(ORIGIN), List.of("GET"),
            List.of(CUSTOM_HEADER), List.of(ETAG), true, CUSTOM_MAX_AGE);

        assertThat(properties.allowedOrigins()).containsExactly(ORIGIN);
        assertThat(properties.allowedMethods()).containsExactly("GET");
        assertThat(properties.allowedHeaders()).containsExactly(CUSTOM_HEADER);
        assertThat(properties.exposedHeaders()).containsExactly(ETAG);
        assertThat(properties.allowCredentials()).isTrue();
        assertThat(properties.maxAgeSeconds()).isEqualTo(CUSTOM_MAX_AGE);
    }

    @Test
    void shouldDefensivelyCopyBoundLists() {

        final List<String> origins = new ArrayList<>(List.of(ORIGIN));
        final CorsProperties properties = new CorsProperties(true, origins, null, null, null, false, 0L);

        origins.add("https://evil.example.com");

        assertThat(properties.allowedOrigins()).containsExactly(ORIGIN);
        assertThatThrownBy(() -> properties.allowedOrigins().add("x"))
            .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void shouldFallBackToDefaultsWhenListsEmpty() {

        final CorsProperties properties
            = new CorsProperties(true, List.of(), List.of(), List.of(), List.of(), false, 0L);

        assertThat(properties.allowedMethods()).isEqualTo(DEFAULT_METHODS);
        assertThat(properties.allowedHeaders()).containsExactly(CorsProperties.WILDCARD);
        assertThat(properties.exposedHeaders()).isEqualTo(DEFAULT_EXPOSED);
    }
}
