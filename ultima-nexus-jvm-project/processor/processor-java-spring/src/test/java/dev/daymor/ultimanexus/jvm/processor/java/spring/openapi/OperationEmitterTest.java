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

import java.util.LinkedHashSet;
import java.util.Set;

import com.squareup.javapoet.AnnotationSpec;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.openapi.ApiMetaConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link OperationEmitter}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class OperationEmitterTest {

    @Test
    void shouldReturnNullForDisabledConfig() {

        assertThat(OperationEmitter.build(ApiMetaConfig.disabled())).isNull();
    }

    @Test
    void shouldReturnNullWhenEnabledButNoAttributeSet() {

        final ApiMetaConfig empty = new ApiMetaConfig(true, "", "", Set.of(), ApiMetaConfig.Versioning.DEFAULT,
            ApiMetaConfig.Deprecation.NONE, ApiMetaConfig.ContentTypes.DEFAULTS);

        assertThat(OperationEmitter.build(empty)).isNull();
    }

    @Test
    void shouldEmitSummaryDescriptionAndTagsWhenSet() {

        final Set<String> tags = new LinkedHashSet<>();
        tags.add("Tenancy");
        tags.add("Public");
        final ApiMetaConfig config = new ApiMetaConfig(true, "Manage companies", "Detailed company description.", tags,
            ApiMetaConfig.Versioning.DEFAULT, ApiMetaConfig.Deprecation.NONE, ApiMetaConfig.ContentTypes.DEFAULTS);

        final AnnotationSpec spec = OperationEmitter.build(config);
        assertThat(spec).isNotNull();
        final String rendered = spec.toString();
        assertThat(rendered).contains("summary = \"Manage companies\"");
        assertThat(rendered).contains("description = \"Detailed company description.\"");
        assertThat(rendered).contains("tags = {");
        final int tenancyIndex = rendered.indexOf("\"Tenancy\"");
        final int publicIndex = rendered.indexOf("\"Public\"");
        assertThat(tenancyIndex).isPositive();
        assertThat(publicIndex).isGreaterThan(tenancyIndex);
    }

    @Test
    void shouldEmitDeprecatedFlagWhenSet() {

        final ApiMetaConfig config = new ApiMetaConfig(true, "Title", "", Set.of(), ApiMetaConfig.Versioning.DEFAULT,
            new ApiMetaConfig.Deprecation(true, "2026-06-01", "", ""), ApiMetaConfig.ContentTypes.DEFAULTS);

        final AnnotationSpec spec = OperationEmitter.build(config);
        assertThat(spec).isNotNull();
        assertThat(spec.toString()).contains("deprecated = true");
    }
}
