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
import java.util.Set;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.openapi.ApiMetaConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link VersioningEmitter} covering the native
 * {@code @RequestMapping(version=...)} constraint and the
 * explicit content-type override paths.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class VersioningEmitterTest {

    /** Shared REST path used across most cases. */
    private static final String COMPANIES_PATH = "/companies";

    /** Quoted form of {@link #COMPANIES_PATH} for {@code AnnotationSpec.toString} assertions. */
    private static final String QUOTED_COMPANIES_PATH = "\"/companies\"";

    /** Member name fragment shared by absence checks on {@code @RequestMapping}. */
    private static final String HEADERS_MEMBER = "headers";

    /** Member name fragment shared by absence checks on {@code @RequestMapping}. */
    private static final String PARAMS_MEMBER = "params";

    /** {@code produces} member name shared across absence-checks. */
    private static final String PRODUCES_MEMBER = "produces";

    /** {@code consumes} member name shared across absence-checks. */
    private static final String CONSUMES_MEMBER = "consumes";

    /** {@code version} member name shared across assertions. */
    private static final String VERSION_MEMBER = "version";

    /** {@code @PostMapping} target shared by the methodMapping-helper tests. */
    private static final ClassName MAPPING_TYPE_POST
        = ClassName.get("org.springframework.web.bind.annotation", "PostMapping");

    /** JSON-API vendor media type shared by the explicit-override fixtures. */
    private static final String JSON_API_MEDIA_TYPE = "application/vnd.api+json";

    /** Plain JSON media type shared by the explicit-override fixtures. */
    private static final String JSON_MEDIA_TYPE = "application/json";

    /** Merge-patch media type shared by the explicit-override fixtures. */
    private static final String MERGE_PATCH_MEDIA_TYPE = "application/merge-patch+json";

    /** Quoted-array opener for {@code produces = {"..."}} assertions. */
    private static final String PRODUCES_OPEN = "produces = {\"";

    /** Quoted-array separator for multi-element media-type assertions. */
    private static final String ARRAY_SEP = "\", \"";

    @Test
    void shouldEmitPlainRequestMappingWhenApiMetaDisabled() {

        final AnnotationSpec mapping = VersioningEmitter.controllerMapping(COMPANIES_PATH, ApiMetaConfig.disabled());

        assertThat(mapping.toString()).contains(QUOTED_COMPANIES_PATH)
            .doesNotContain(VERSION_MEMBER)
            .doesNotContain(HEADERS_MEMBER)
            .doesNotContain(PARAMS_MEMBER);
    }

    @Test
    void shouldNotEmitVersionForBaselineVersionOne() {

        final ApiMetaConfig apiMeta = enabledApiMeta(new ApiMetaConfig.Versioning(1, false));

        final AnnotationSpec mapping = VersioningEmitter.controllerMapping(COMPANIES_PATH, apiMeta);

        assertThat(mapping.toString()).contains(QUOTED_COMPANIES_PATH).doesNotContain(VERSION_MEMBER);
    }

    @Test
    void shouldEmitNativeVersionAttributeWhenVersioned() {

        final ApiMetaConfig apiMeta = enabledApiMeta(new ApiMetaConfig.Versioning(2, false));

        final AnnotationSpec mapping = VersioningEmitter.controllerMapping(COMPANIES_PATH, apiMeta);

        assertThat(mapping.toString()).contains(QUOTED_COMPANIES_PATH)
            .contains("version = \"2\"")
            .doesNotContain(HEADERS_MEMBER)
            .doesNotContain(PARAMS_MEMBER)
            .doesNotContain(PRODUCES_MEMBER);
    }

    @Test
    void shouldEmitVersionForHigherVersionNumbers() {

        final ApiMetaConfig apiMeta = enabledApiMeta(new ApiMetaConfig.Versioning(5, false));

        final AnnotationSpec mapping = VersioningEmitter.controllerMapping(COMPANIES_PATH, apiMeta);

        assertThat(mapping.toString()).contains(QUOTED_COMPANIES_PATH).contains("version = \"5\"");
    }

    @Test
    void shouldOverrideProducesWithExplicitContentTypesArray() {

        final ApiMetaConfig apiMeta = enabledApiMeta(new ApiMetaConfig.Versioning(1, false),
            new ApiMetaConfig.ContentTypes(List.of(JSON_API_MEDIA_TYPE, JSON_MEDIA_TYPE), List.of()));

        final AnnotationSpec mapping = VersioningEmitter.controllerMapping(COMPANIES_PATH, apiMeta);

        assertThat(mapping.toString()).contains(QUOTED_COMPANIES_PATH)
            .contains(PRODUCES_OPEN + JSON_API_MEDIA_TYPE + ARRAY_SEP + JSON_MEDIA_TYPE + "\"}")
            .doesNotContain(CONSUMES_MEMBER);
    }

    @Test
    void shouldCombineNativeVersionAndExplicitProduces() {

        final ApiMetaConfig apiMeta = enabledApiMeta(new ApiMetaConfig.Versioning(3, false),
            new ApiMetaConfig.ContentTypes(List.of(JSON_API_MEDIA_TYPE), List.of()));

        final AnnotationSpec mapping = VersioningEmitter.controllerMapping(COMPANIES_PATH, apiMeta);

        assertThat(mapping.toString()).contains("version = \"3\"").contains(PRODUCES_OPEN + JSON_API_MEDIA_TYPE + "\"");
    }

    @Test
    void shouldNeverEmitConsumesAtClassLevelEvenWhenExplicitContentTypesProvided() {

        final ApiMetaConfig apiMeta = enabledApiMeta(new ApiMetaConfig.Versioning(1, false),
            new ApiMetaConfig.ContentTypes(List.of(), List.of(MERGE_PATCH_MEDIA_TYPE)));

        final AnnotationSpec mapping = VersioningEmitter.controllerMapping(COMPANIES_PATH, apiMeta);

        assertThat(mapping.toString()).contains(QUOTED_COMPANIES_PATH)
            .doesNotContain(CONSUMES_MEMBER)
            .doesNotContain(PRODUCES_MEMBER);
    }

    @Test
    void shouldLeavePassThroughWhenContentTypesAreEmpty() {

        final ApiMetaConfig apiMeta
            = enabledApiMeta(new ApiMetaConfig.Versioning(1, false), ApiMetaConfig.ContentTypes.DEFAULTS);

        final AnnotationSpec mapping = VersioningEmitter.controllerMapping(COMPANIES_PATH, apiMeta);

        assertThat(mapping.toString()).contains(QUOTED_COMPANIES_PATH)
            .doesNotContain(PRODUCES_MEMBER)
            .doesNotContain(CONSUMES_MEMBER);
    }

    @Test
    void shouldReturnEmptyConsumesFromConsumesForWhenApiMetaDisabledOrNoOverride() {

        assertThat(VersioningEmitter.consumesFor(ApiMetaConfig.disabled())).isEmpty();
        assertThat(VersioningEmitter.consumesFor(enabledApiMeta(new ApiMetaConfig.Versioning(2, false)))).isEmpty();
    }

    @Test
    void shouldReturnExplicitConsumesFromConsumesForWhenContentTypesOverridePresent() {

        final ApiMetaConfig apiMeta = enabledApiMeta(new ApiMetaConfig.Versioning(1, false),
            new ApiMetaConfig.ContentTypes(List.of(), List.of(MERGE_PATCH_MEDIA_TYPE, JSON_MEDIA_TYPE)));

        assertThat(VersioningEmitter.consumesFor(apiMeta)).containsExactly(MERGE_PATCH_MEDIA_TYPE, JSON_MEDIA_TYPE);
    }

    @Test
    void shouldReturnNullMethodMappingWhenConsumesIsEmpty() {

        assertThat(VersioningEmitter.methodMapping(MAPPING_TYPE_POST, List.of(), List.of())).isNull();
    }

    @Test
    void shouldRenderMethodMappingAsAnnotationWithConsumesArrayWhenConsumesNonEmpty() {

        final AnnotationSpec rootMapping = VersioningEmitter.methodMapping(MAPPING_TYPE_POST,
            List.of(JSON_API_MEDIA_TYPE, JSON_MEDIA_TYPE), List.of());
        final AnnotationSpec byIdMapping
            = VersioningEmitter.methodMapping(MAPPING_TYPE_POST, List.of(JSON_MEDIA_TYPE), List.of("/{id}"));
        final AnnotationSpec filteredMapping
            = VersioningEmitter.methodMapping(MAPPING_TYPE_POST, List.of(JSON_MEDIA_TYPE), List.of("", "/"));

        assertThat(rootMapping).isNotNull();
        assertThat(rootMapping.toString()).contains("@org.springframework.web.bind.annotation.PostMapping")
            .contains("consumes = {\"" + JSON_API_MEDIA_TYPE + ARRAY_SEP + JSON_MEDIA_TYPE + "\"}")
            .doesNotContain("value");
        assertThat(byIdMapping).isNotNull();
        assertThat(byIdMapping.toString()).contains("value = {\"/{id}\"}").contains("consumes = ");
        assertThat(filteredMapping).isNotNull();
        assertThat(filteredMapping.toString()).contains("value = {\"" + ARRAY_SEP + "/\"}");
    }

    private static ApiMetaConfig enabledApiMeta(final ApiMetaConfig.Versioning versioning) {

        return enabledApiMeta(versioning, ApiMetaConfig.ContentTypes.DEFAULTS);
    }

    private static ApiMetaConfig enabledApiMeta(
        final ApiMetaConfig.Versioning versioning, final ApiMetaConfig.ContentTypes contentTypes) {

        return new ApiMetaConfig(true, "", "", Set.of(), versioning, ApiMetaConfig.Deprecation.NONE, contentTypes);
    }
}
