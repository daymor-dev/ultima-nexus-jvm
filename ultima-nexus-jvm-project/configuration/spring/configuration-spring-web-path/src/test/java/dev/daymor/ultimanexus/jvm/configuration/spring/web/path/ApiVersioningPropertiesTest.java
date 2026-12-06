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

package dev.daymor.ultimanexus.jvm.configuration.spring.web.path;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ApiVersioningProperties} binding, driven through the same
 * {@link Binder} Spring Boot uses, so the keys under test are the keys a consumer writes.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ApiVersioningPropertiesTest {

    /** The vendor media type of the example application. */
    private static final String VENDOR_TYPE = "application/vnd.application+json";

    /** The header name used by the header strategy. */
    private static final String VERSION_HEADER = "X-API-Version";

    /** The value of a boolean switch that is on. */
    private static final String ON = "true";

    @Test
    void shouldLeaveEveryStrategyUnsetWhenNothingIsConfigured() {

        final ApiVersioningProperties properties = bind(Map.of());

        assertThat(properties.use().header()).isNull();
        assertThat(properties.use().mediaType()).isNull();
        assertThat(properties.use().mediaTypeParameter()).isEqualTo("version");
        assertThat(properties.supported()).isEmpty();
    }

    @Test
    void shouldBindMediaTypeWithoutBracketKey() {

        final ApiVersioningProperties properties
            = bind(Map.of("ultima-nexus.api-versioning.use.media-type", VENDOR_TYPE));

        assertThat(properties.use().mediaType()).isEqualTo(VENDOR_TYPE);
    }

    @Test
    void shouldBindEveryKey() {

        final ApiVersioningProperties properties = bind(Map.of("ultima-nexus.api-versioning.use.header", VERSION_HEADER,
            "ultima-nexus.api-versioning.use.query-parameter", "v", "ultima-nexus.api-versioning.use.path-segment", "1",
            "ultima-nexus.api-versioning.use.media-type-parameter", "rev", "ultima-nexus.api-versioning.supported",
            "1,2", "ultima-nexus.api-versioning.default-version", "2", "ultima-nexus.api-versioning.required", ON,
            "ultima-nexus.api-versioning.detect-supported-versions", ON));

        assertThat(properties.use().header()).isEqualTo(VERSION_HEADER);
        assertThat(properties.use().queryParameter()).isEqualTo("v");
        assertThat(properties.use().pathSegment()).isEqualTo(1);
        assertThat(properties.use().mediaTypeParameter()).isEqualTo("rev");
        assertThat(properties.supported()).isEqualTo(List.of("1", "2"));
        assertThat(properties.defaultVersion()).isEqualTo("2");
        assertThat(properties.required()).isTrue();
        assertThat(properties.detectSupportedVersions()).isTrue();
    }

    private static ApiVersioningProperties bind(final Map<String, String> source) {

        return new Binder(new MapConfigurationPropertySource(source)).bindOrCreate(ApiVersioningProperties.PREFIX,
            ApiVersioningProperties.class);
    }
}
