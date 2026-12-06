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

import dev.daymor.ultimanexus.jvm.processor.common.openapi.ApiInfoConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link OpenApiDefinitionEmitter}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class OpenApiDefinitionEmitterTest {

    /** Shared title used across the well-formed test cases. */
    private static final String ACME_TITLE = "Acme API";

    /** Shared version used across the well-formed test cases. */
    private static final String ACME_VERSION = "1.0";

    @Test
    void shouldReturnNullForDisabledConfig() {

        assertThat(OpenApiDefinitionEmitter.build(ApiInfoConfig.disabled())).isNull();
    }

    @Test
    void shouldEmitMinimalDefinitionWithJustTitleAndVersion() {

        final ApiInfoConfig config = new ApiInfoConfig(true, ACME_TITLE, "", ACME_VERSION, ApiInfoConfig.Contact.EMPTY,
            ApiInfoConfig.License.EMPTY, ApiInfoConfig.Metadata.EMPTY);

        final AnnotationSpec spec = OpenApiDefinitionEmitter.build(config);
        assertThat(spec).isNotNull();
        final String rendered = spec.toString();
        assertThat(rendered).contains("OpenAPIDefinition");
        assertThat(rendered).contains("title = \"" + ACME_TITLE + '"');
        assertThat(rendered).contains("version = \"" + ACME_VERSION + '"');
        assertThat(rendered).doesNotContain("contact");
        assertThat(rendered).doesNotContain("license");
        assertThat(rendered).doesNotContain("servers");
    }

    @Test
    void shouldEmitContactBlockWhenAnyContactFieldSet() {

        final ApiInfoConfig config = new ApiInfoConfig(true, ACME_TITLE, "", ACME_VERSION,
            new ApiInfoConfig.Contact("Acme API Team", "api@acme.example", ""), ApiInfoConfig.License.EMPTY,
            ApiInfoConfig.Metadata.EMPTY);

        final AnnotationSpec spec = OpenApiDefinitionEmitter.build(config);
        assertThat(spec).isNotNull();
        final String rendered = spec.toString();
        assertThat(rendered).contains("contact = @");
        assertThat(rendered).contains("name = \"Acme API Team\"");
        assertThat(rendered).contains("email = \"api@acme.example\"");
        assertThat(rendered).doesNotContain("url = \"\"");
    }

    @Test
    void shouldEmitServerArrayWhenServersSet() {

        final ApiInfoConfig config = new ApiInfoConfig(true, ACME_TITLE, "", ACME_VERSION, ApiInfoConfig.Contact.EMPTY,
            ApiInfoConfig.License.EMPTY,
            new ApiInfoConfig.Metadata(List.of("https://prod.example.com", "https://staging.example.com"), "",
                ApiInfoConfig.Metadata.DEFAULT_MEDIA_TYPE_VENDOR, ApiInfoConfig.Metadata.STRATEGY_URL));

        final AnnotationSpec spec = OpenApiDefinitionEmitter.build(config);
        assertThat(spec).isNotNull();
        final String rendered = spec.toString();
        assertThat(rendered).contains("servers = {");
        final int prodIndex = rendered.indexOf("\"https://prod.example.com\"");
        final int stagingIndex = rendered.indexOf("\"https://staging.example.com\"");
        assertThat(prodIndex).isPositive();
        assertThat(stagingIndex).isGreaterThan(prodIndex);
    }
}
