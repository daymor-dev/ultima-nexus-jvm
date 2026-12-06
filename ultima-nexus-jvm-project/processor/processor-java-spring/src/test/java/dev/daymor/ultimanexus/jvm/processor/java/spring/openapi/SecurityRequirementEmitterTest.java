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

import dev.daymor.ultimanexus.jvm.processor.common.openapi.ApiSecurityConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link SecurityRequirementEmitter}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SecurityRequirementEmitterTest {

    @Test
    void shouldReturnNullForDisabledConfig() {

        assertThat(SecurityRequirementEmitter.build(ApiSecurityConfig.disabled())).isNull();
    }

    @Test
    void shouldEmitRequirementWithResolvedDefaultName() {

        final ApiSecurityConfig config
            = new ApiSecurityConfig(true, List.of(ApiSecurityConfig.Scheme.BEARER_JWT), "bearerAuth");

        final AnnotationSpec spec = SecurityRequirementEmitter.build(config);
        assertThat(spec).isNotNull();
        final String rendered = spec.toString();
        assertThat(rendered).contains("SecurityRequirement");
        assertThat(rendered).contains("name = \"bearerAuth\"");
    }

    @Test
    void shouldHonourCustomDefaultSchemeName() {

        final ApiSecurityConfig config = new ApiSecurityConfig(true,
            List.of(ApiSecurityConfig.Scheme.BEARER_JWT, ApiSecurityConfig.Scheme.API_KEY_HEADER), "apiKeyHeader");

        final AnnotationSpec spec = SecurityRequirementEmitter.build(config);
        assertThat(spec).isNotNull();
        assertThat(spec.toString()).contains("name = \"apiKeyHeader\"");
    }
}
