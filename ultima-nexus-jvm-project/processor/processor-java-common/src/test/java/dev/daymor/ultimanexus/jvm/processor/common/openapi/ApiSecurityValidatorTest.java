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

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ApiSecurityValidator}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ApiSecurityValidatorTest {

    /** Scheme name expected on {@link ApiSecurityConfig.Scheme#BEARER_JWT}. */
    private static final String BEARER_AUTH_NAME = "bearerAuth";

    /** Scheme name expected on {@link ApiSecurityConfig.Scheme#API_KEY_HEADER}; reused across assertions. */
    private static final String API_KEY_HEADER_NAME = "apiKeyHeader";

    /** Diagnostic-recording environment — fresh per test. */
    private FakeSourceEnvironment environment;

    /** The source type passed to the validator. */
    private SourceType source;

    @BeforeEach
    void setUp() {

        environment = new FakeSourceEnvironment();
        source = FakeSourceType.of("com.example.Api", SourceShape.RECORD, List.of(), List.of());
    }

    @Test
    void shouldSilentlyPassForDisabledConfig() {

        ApiSecurityValidator.validate(ApiSecurityConfig.disabled(), source, environment);

        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldAcceptSingleSchemeWithEmptyDefault() {

        final ApiSecurityConfig config = new ApiSecurityConfig(true, List.of(ApiSecurityConfig.Scheme.BEARER_JWT), "");

        ApiSecurityValidator.validate(config, source, environment);

        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldAcceptDefaultMatchingDeclaredScheme() {

        final ApiSecurityConfig config = new ApiSecurityConfig(true,
            List.of(ApiSecurityConfig.Scheme.BEARER_JWT, ApiSecurityConfig.Scheme.API_KEY_HEADER), API_KEY_HEADER_NAME);

        ApiSecurityValidator.validate(config, source, environment);

        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldRejectDuplicateSchemes() {

        final ApiSecurityConfig config = new ApiSecurityConfig(true,
            List.of(ApiSecurityConfig.Scheme.BEARER_JWT, ApiSecurityConfig.Scheme.BEARER_JWT), BEARER_AUTH_NAME);

        ApiSecurityValidator.validate(config, source, environment);

        assertThat(environment.recorded().errors()).singleElement()
            .asString()
            .contains("schemes contains duplicate entries");
    }

    @Test
    void shouldRejectDefaultNotInDeclaredSchemes() {

        final ApiSecurityConfig config
            = new ApiSecurityConfig(true, List.of(ApiSecurityConfig.Scheme.BEARER_JWT), API_KEY_HEADER_NAME);

        ApiSecurityValidator.validate(config, source, environment);

        assertThat(environment.recorded().errors()).singleElement()
            .asString()
            .contains("defaultScheme 'apiKeyHeader' is not declared");
    }
}
