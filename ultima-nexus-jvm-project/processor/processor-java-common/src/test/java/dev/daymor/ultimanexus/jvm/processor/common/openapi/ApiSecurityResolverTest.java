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

package dev.daymor.ultimanexus.jvm.processor.common.openapi;

import java.util.List;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ApiSecurityResolver}, covering the fallbacks that
 * decide which security schemes a generated OpenAPI document declares.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ApiSecurityResolverTest {

    /** The declaring type used across the cases. */
    private static final String OWNER = "com.example.Application";

    /** Attribute name backing {@code @ApiSecurity.schemes}. */
    private static final String SCHEMES_ATTR = "schemes";

    /** Attribute name backing {@code @ApiSecurity.defaultScheme}. */
    private static final String DEFAULT_SCHEME_ATTR = "defaultScheme";

    /** The {@code @ApiSecurity.BEARER_JWT} scheme name expected after a fallback. */
    private static final String BEARER_AUTH_NAME = "bearerAuth";

    /** Enum constant name for {@link ApiSecurityConfig.Scheme#BEARER_JWT}. */
    private static final String BEARER_JWT_ENUM = "BEARER_JWT";

    /** Enum constant name for {@link ApiSecurityConfig.Scheme#API_KEY_HEADER}. */
    private static final String API_KEY_HEADER_ENUM = "API_KEY_HEADER";

    /** Resolved scheme name for {@link ApiSecurityConfig.Scheme#API_KEY_HEADER}. */
    private static final String API_KEY_HEADER_NAME = "apiKeyHeader";

    @Test
    void shouldReturnDisabledWhenAnnotationAbsent() {

        final SourceType type = FakeSourceType.of(OWNER, SourceShape.CONCRETE_CLASS, List.of(), List.of());

        final ApiSecurityConfig config = ApiSecurityResolver.resolve(type);

        assertThat(config).isSameAs(ApiSecurityConfig.disabled());
    }

    @Test
    void shouldFallBackToBearerWhenSchemesAttributeAbsent() {

        final SourceType type = typeWithApiSecurity(FakeSourceAnnotation.of(ApiSecurityResolver.API_SECURITY_FQN));

        final ApiSecurityConfig config = ApiSecurityResolver.resolve(type);

        assertThat(config.enabled()).isTrue();
        assertThat(config.schemes()).containsExactly(ApiSecurityConfig.Scheme.BEARER_JWT);
        assertThat(config.defaultSchemeName()).isEqualTo(BEARER_AUTH_NAME);
    }

    @Test
    void shouldFallBackToBearerWhenSchemesArrayIsEmpty() {

        final SourceType type = typeWithApiSecurity(
            FakeSourceAnnotation.of(ApiSecurityResolver.API_SECURITY_FQN).with(SCHEMES_ATTR, List.of()));

        final ApiSecurityConfig config = ApiSecurityResolver.resolve(type);

        assertThat(config.schemes()).containsExactly(ApiSecurityConfig.Scheme.BEARER_JWT);
    }

    @Test
    void shouldReadDeclaredSchemesWhenWellFormed() {

        final SourceType type = typeWithApiSecurity(FakeSourceAnnotation.of(ApiSecurityResolver.API_SECURITY_FQN)
            .with(SCHEMES_ATTR, List.of(BEARER_JWT_ENUM, API_KEY_HEADER_ENUM)));

        final ApiSecurityConfig config = ApiSecurityResolver.resolve(type);

        assertThat(config.schemes()).containsExactly(ApiSecurityConfig.Scheme.BEARER_JWT,
            ApiSecurityConfig.Scheme.API_KEY_HEADER);
        assertThat(config.defaultSchemeName()).isEqualTo(BEARER_AUTH_NAME);
    }

    @Test
    void shouldUseExplicitDefaultSchemeWhenSet() {

        final SourceType type = typeWithApiSecurity(FakeSourceAnnotation.of(ApiSecurityResolver.API_SECURITY_FQN)
            .with(SCHEMES_ATTR, List.of(BEARER_JWT_ENUM, API_KEY_HEADER_ENUM))
            .with(DEFAULT_SCHEME_ATTR, API_KEY_HEADER_NAME));

        final ApiSecurityConfig config = ApiSecurityResolver.resolve(type);

        assertThat(config.defaultSchemeName()).isEqualTo(API_KEY_HEADER_NAME);
    }

    private static SourceType typeWithApiSecurity(final FakeSourceAnnotation annotation) {

        return FakeSourceType.of(OWNER, SourceShape.CONCRETE_CLASS, List.of(), List.of()).withAnnotation(annotation);
    }
}
