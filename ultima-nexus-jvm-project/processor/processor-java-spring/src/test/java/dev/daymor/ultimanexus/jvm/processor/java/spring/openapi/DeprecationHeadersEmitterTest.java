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

package dev.daymor.ultimanexus.jvm.processor.java.spring.openapi;

import java.util.List;

import com.squareup.javapoet.AnnotationSpec;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.openapi.ApiMetaConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link DeprecationHeadersEmitter}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class DeprecationHeadersEmitterTest {

    /** Header count when {@code deprecatedSince} + {@code sunsetAt} + {@code replacedBy} are all set. */
    private static final int ALL_HEADERS_SIZE = 3;

    /** Shared deprecation date referenced by multiple test cases. */
    private static final String DEPRECATED_SINCE = "2026-06-01";

    /** Shared sunset date referenced by multiple test cases. */
    private static final String SUNSET_AT = "2026-12-31";

    /** Shared successor-version URL referenced by multiple test cases. */
    private static final String REPLACED_BY = "https://api.example.com/v2";

    @Test
    void shouldReturnEmptyListWhenNotDeprecated() {

        assertThat(DeprecationHeadersEmitter.build(ApiMetaConfig.Deprecation.NONE)).isEmpty();
    }

    @Test
    void shouldReturnEmptyListWhenDeprecatedButNoMetadata() {

        assertThat(DeprecationHeadersEmitter.build(new ApiMetaConfig.Deprecation(true, "", "", ""))).isEmpty();
    }

    @Test
    void shouldEmitOnlyDeprecationHeaderWhenSinceSet() {

        final List<AnnotationSpec> headers
            = DeprecationHeadersEmitter.build(new ApiMetaConfig.Deprecation(true, DEPRECATED_SINCE, "", ""));

        assertThat(headers).hasSize(1);
        assertThat(headers.get(0).toString()).contains("name = \"Deprecation\"").contains(DEPRECATED_SINCE);
    }

    @Test
    void shouldEmitAllThreeHeadersForFullyPopulatedDeprecation() {

        final List<AnnotationSpec> headers = DeprecationHeadersEmitter
            .build(new ApiMetaConfig.Deprecation(true, DEPRECATED_SINCE, SUNSET_AT, REPLACED_BY));

        assertThat(headers).hasSize(ALL_HEADERS_SIZE);
        assertThat(headers.get(0).toString()).contains("\"Deprecation\"");
        assertThat(headers.get(1).toString()).contains("\"Sunset\"").contains(SUNSET_AT);
        assertThat(headers.get(2).toString()).contains("\"Link\"").contains(REPLACED_BY);
    }
}
