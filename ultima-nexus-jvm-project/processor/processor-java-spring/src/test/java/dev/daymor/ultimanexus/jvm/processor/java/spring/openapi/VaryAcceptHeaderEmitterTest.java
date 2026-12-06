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
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.openapi.ApiInfoConfig;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.ApiMetaConfig;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.OperationKind;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link VaryAcceptHeaderEmitter} verifying that the
 * {@code @Header(name="Vary")} spec entry is emitted only on read
 * operations of a versioned entity when the application uses the
 * {@code MEDIA_TYPE} versioning strategy. Regresses if a downstream
 * emitter ever decides to attach the header on writes, on a baseline
 * (unversioned) entity, or under a non-{@code MEDIA_TYPE} strategy —
 * which would silently mislead clients about cache keying.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class VaryAcceptHeaderEmitterTest {

    /** Versioned entity metadata (version 2). */
    private static final ApiMetaConfig VERSIONED = versionedApiMeta(2);

    /** Baseline (unversioned) entity metadata (version 1). */
    private static final ApiMetaConfig BASELINE = versionedApiMeta(1);

    /** Application info using the {@code MEDIA_TYPE} strategy. */
    private static final ApiInfoConfig MEDIA_TYPE_APP = appInfo(ApiInfoConfig.Metadata.STRATEGY_MEDIA_TYPE);

    /** Application info using the {@code URL} strategy. */
    private static final ApiInfoConfig URL_APP = appInfo(ApiInfoConfig.Metadata.STRATEGY_URL);

    /** Application info using the {@code HEADER} strategy. */
    private static final ApiInfoConfig HEADER_APP = appInfo(ApiInfoConfig.Metadata.STRATEGY_HEADER);

    /** Application info using the {@code PARAM} strategy. */
    private static final ApiInfoConfig PARAM_APP = appInfo(ApiInfoConfig.Metadata.STRATEGY_PARAM);

    /** AssertJ description prefix for parameterised per-kind assertions. */
    private static final String KIND_DESCRIPTION = "kind=%s";

    private static ApiMetaConfig versionedApiMeta(final int version) {

        return new ApiMetaConfig(true, "", "", Set.of(), new ApiMetaConfig.Versioning(version, false),
            ApiMetaConfig.Deprecation.NONE, ApiMetaConfig.ContentTypes.DEFAULTS);
    }

    private static ApiInfoConfig appInfo(final String strategy) {

        return new ApiInfoConfig(true, "", "", "", ApiInfoConfig.Contact.EMPTY, ApiInfoConfig.License.EMPTY,
            new ApiInfoConfig.Metadata(List.of(), "", ApiInfoConfig.Metadata.DEFAULT_MEDIA_TYPE_VENDOR, strategy));
    }

    @Test
    void shouldReturnNullWhenStrategyIsMediaTypeAndOperationIsWrite() {

        for (final OperationKind kind: List.of(OperationKind.SAVE, OperationKind.UPDATE, OperationKind.PATCH,
            OperationKind.DELETE_BY_ID, OperationKind.SAVE_ALL, OperationKind.DELETE_FILTERED)) {

            assertThat(VaryAcceptHeaderEmitter.build(VERSIONED, MEDIA_TYPE_APP, kind)).as(KIND_DESCRIPTION, kind)
                .isNull();
        }
    }

    @Test
    void shouldEmitHeaderWhenStrategyIsMediaTypeAndOperationIsVersionedRead() {

        for (final OperationKind kind: List.of(OperationKind.FIND_BY_ID, OperationKind.FIND_ALL, OperationKind.COUNT,
            OperationKind.AGGREGATE)) {

            final AnnotationSpec header = VaryAcceptHeaderEmitter.build(VERSIONED, MEDIA_TYPE_APP, kind);
            assertThat(header).as(KIND_DESCRIPTION, kind).isNotNull();
            assertThat(header.toString()).contains('"' + VaryAcceptHeaderEmitter.VARY_HEADER + '"')
                .contains('"' + VaryAcceptHeaderEmitter.ACCEPT_TOKEN + '"');
        }
    }

    @Test
    void shouldReturnNullForBaselineEntityEvenUnderMediaTypeStrategy() {

        assertThat(VaryAcceptHeaderEmitter.build(BASELINE, MEDIA_TYPE_APP, OperationKind.FIND_BY_ID)).isNull();
    }

    @Test
    void shouldReturnNullForReadOperationWhenStrategyIsUrl() {

        assertThat(VaryAcceptHeaderEmitter.build(VERSIONED, URL_APP, OperationKind.FIND_BY_ID)).isNull();
    }

    @Test
    void shouldReturnNullForReadOperationWhenStrategyIsHeader() {

        assertThat(VaryAcceptHeaderEmitter.build(VERSIONED, HEADER_APP, OperationKind.FIND_ALL)).isNull();
    }

    @Test
    void shouldReturnNullForReadOperationWhenStrategyIsParam() {

        assertThat(VaryAcceptHeaderEmitter.build(VERSIONED, PARAM_APP, OperationKind.COUNT)).isNull();
    }

    @Test
    void shouldReturnNullWhenApiMetaDisabled() {

        assertThat(VaryAcceptHeaderEmitter.build(ApiMetaConfig.disabled(), MEDIA_TYPE_APP, OperationKind.FIND_BY_ID))
            .isNull();
    }
}
