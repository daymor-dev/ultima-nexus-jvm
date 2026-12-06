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

import com.squareup.javapoet.AnnotationSpec;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.openapi.ApiMetaConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link DeprecatedApiAnnotationEmitter}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class DeprecatedApiAnnotationEmitterTest {

    /** Successor URL shared across multiple assertions. */
    private static final String SUCCESSOR_URL = "https://api.example.com/v2/tags";

    /** ISO-8601 deprecation date shared across multiple assertions. */
    private static final String DEPRECATED_SINCE_ISO = "2026-06-01";

    /** ISO-8601 sunset date shared across multiple assertions. */
    private static final String SUNSET_AT_ISO = "2026-12-31";

    /** Simple-name fragment of the framework runtime annotation. */
    private static final String DEPRECATED_API_SIMPLE_NAME = "DeprecatedApi";

    /** Member name fragment shared by absence and presence assertions. */
    private static final String DEPRECATED_SINCE_MEMBER = "deprecatedSince";

    /** Member name fragment shared by the absence-assertion calls. */
    private static final String SUNSET_AT_MEMBER = "sunsetAt";

    /** Member name fragment shared by the absence-assertion calls. */
    private static final String REPLACED_BY_MEMBER = "replacedBy";

    /** Shared {@code "<name> = \""} prefix template fragment. */
    private static final String MEMBER_PREFIX = " = \"";

    /** Quoted-rendered form of the {@code @DeprecatedApi.deprecatedSince} attribute. */
    private static final String EXPECTED_SINCE_MEMBER
        = DEPRECATED_SINCE_MEMBER + MEMBER_PREFIX + DEPRECATED_SINCE_ISO + '"';

    @Test
    void shouldNameTheReactiveMarkerWhenTheReactiveStackAsksForIt() {

        final AnnotationSpec annotation
            = DeprecatedApiAnnotationEmitter.build(new ApiMetaConfig.Deprecation(true, DEPRECATED_SINCE_ISO, "", ""),
                DeprecatedApiAnnotationEmitter.REACTIVE_MARKER);

        assertThat(annotation.type.toString())
            .isEqualTo("dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.deprecation.DeprecatedApi");
    }

    @Test
    void shouldKeepTheServletMarkerForTheDefaultOverload() {

        final AnnotationSpec annotation
            = DeprecatedApiAnnotationEmitter.build(new ApiMetaConfig.Deprecation(true, DEPRECATED_SINCE_ISO, "", ""));

        assertThat(annotation.type.toString()).contains(".web.mvc.deprecation.");
    }

    @Test
    void shouldReturnNullWhenDeprecationIsInert() {

        assertThat(DeprecatedApiAnnotationEmitter.build(ApiMetaConfig.Deprecation.NONE)).isNull();
    }

    @Test
    void shouldReturnNullWhenDeprecatedFlagIsFalseEvenIfDatesProvided() {

        final ApiMetaConfig.Deprecation block
            = new ApiMetaConfig.Deprecation(false, DEPRECATED_SINCE_ISO, SUNSET_AT_ISO, SUCCESSOR_URL);

        assertThat(DeprecatedApiAnnotationEmitter.build(block)).isNull();
    }

    @Test
    void shouldEmitAnnotationWithDeprecatedSinceOnly() {

        final ApiMetaConfig.Deprecation block = new ApiMetaConfig.Deprecation(true, DEPRECATED_SINCE_ISO, "", "");

        final AnnotationSpec annotation = DeprecatedApiAnnotationEmitter.build(block);

        assertThat(annotation).isNotNull();
        final String rendered = annotation.toString();
        assertThat(rendered).contains(DEPRECATED_API_SIMPLE_NAME)
            .contains(EXPECTED_SINCE_MEMBER)
            .doesNotContain(SUNSET_AT_MEMBER)
            .doesNotContain(REPLACED_BY_MEMBER);
    }

    @Test
    void shouldEmitAnnotationWithEveryAttributeWhenAllSet() {

        final ApiMetaConfig.Deprecation block
            = new ApiMetaConfig.Deprecation(true, DEPRECATED_SINCE_ISO, SUNSET_AT_ISO, SUCCESSOR_URL);

        final AnnotationSpec annotation = DeprecatedApiAnnotationEmitter.build(block);

        assertThat(annotation).isNotNull();
        final String rendered = annotation.toString();
        assertThat(rendered).contains(EXPECTED_SINCE_MEMBER)
            .contains(SUNSET_AT_MEMBER + MEMBER_PREFIX + SUNSET_AT_ISO + '"')
            .contains(REPLACED_BY_MEMBER + MEMBER_PREFIX + SUCCESSOR_URL + '"');
    }

    @Test
    void shouldEmitBareAnnotationWhenOnlyDeprecatedFlagIsTrue() {

        final ApiMetaConfig.Deprecation block = new ApiMetaConfig.Deprecation(true, "", "", "");

        final AnnotationSpec annotation = DeprecatedApiAnnotationEmitter.build(block);

        assertThat(annotation).isNotNull();
        final String rendered = annotation.toString();
        assertThat(rendered).contains(DEPRECATED_API_SIMPLE_NAME)
            .doesNotContain(DEPRECATED_SINCE_MEMBER)
            .doesNotContain(SUNSET_AT_MEMBER)
            .doesNotContain(REPLACED_BY_MEMBER);
    }
}
