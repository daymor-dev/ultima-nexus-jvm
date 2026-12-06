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

package dev.daymor.ultimanexus.jvm.processor.java.spring.application;

import java.util.List;
import java.util.Set;

import com.squareup.javapoet.JavaFile;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.openapi.ApiInfoConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link VersioningConfigEmitter} verifying the
 * generated {@code WebMvcConfigurer} translates each application-wide
 * versioning strategy into the matching native
 * {@code ApiVersionConfigurer} resolver, and short-circuits when no
 * configuration is required.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class VersioningConfigEmitterTest {

    /** Target package for the generated configuration class. */
    private static final String PACKAGE_NAME = "com.example";

    /** Processor canonical name stamped into {@code @Generated}. */
    private static final String PROCESSOR_NAME
        = "dev.daymor.ultimanexus.jvm.processor.java.spring.application.ApplicationProcessor";

    /** Custom vendor token for the media-type strategy fixture. */
    private static final String VENDOR = "acme";

    @Test
    void shouldReturnNullWhenNoVersionedEntity() {

        assertThat(VersioningConfigEmitter.emit(PACKAGE_NAME, PROCESSOR_NAME,
            appInfo(ApiInfoConfig.Metadata.STRATEGY_MEDIA_TYPE, VENDOR), Set.of(1))).isNull();
    }

    @Test
    void shouldReturnNullForDefaultUrlStrategyEvenWhenVersioned() {

        assertThat(VersioningConfigEmitter.emit(PACKAGE_NAME, PROCESSOR_NAME,
            appInfo(ApiInfoConfig.Metadata.STRATEGY_URL, VENDOR), Set.of(2))).isNull();
    }

    @Test
    void shouldEmitRequestHeaderResolverForHeaderStrategy() {

        final JavaFile file = VersioningConfigEmitter.emit(PACKAGE_NAME, PROCESSOR_NAME,
            appInfo(ApiInfoConfig.Metadata.STRATEGY_HEADER, VENDOR), Set.of(2));

        assertThat(file).isNotNull();
        assertThat(file.toString()).contains("class ApiVersioningConfiguration")
            .contains("implements WebMvcConfigurer")
            .contains("configureApiVersioning")
            .contains("useRequestHeader(\"X-API-Version\")")
            .contains("detectSupportedVersions(true)");
    }

    @Test
    void shouldEmitQueryParamResolverForParamStrategy() {

        final JavaFile file = VersioningConfigEmitter.emit(PACKAGE_NAME, PROCESSOR_NAME,
            appInfo(ApiInfoConfig.Metadata.STRATEGY_PARAM, VENDOR), Set.of(2));

        assertThat(file).isNotNull();
        assertThat(file.toString()).contains("useQueryParam(\"version\")");
    }

    @Test
    void shouldEmitMediaTypeResolverForMediaTypeStrategy() {

        final JavaFile file = VersioningConfigEmitter.emit(PACKAGE_NAME, PROCESSOR_NAME,
            appInfo(ApiInfoConfig.Metadata.STRATEGY_MEDIA_TYPE, VENDOR), Set.of(2));

        assertThat(file).isNotNull();
        assertThat(file.toString()).contains("useMediaTypeParameter(")
            .contains("application/vnd.acme+json")
            .contains("\"version\"");
    }

    private static ApiInfoConfig appInfo(final String strategy, final String vendor) {

        return new ApiInfoConfig(true, "", "", "", ApiInfoConfig.Contact.EMPTY, ApiInfoConfig.License.EMPTY,
            new ApiInfoConfig.Metadata(List.of(), "", vendor, strategy));
    }
}
