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
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ApiMetaValidator}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ApiMetaValidatorTest {

    /** Valid {@code @ApiMeta} version used in the well-formed test cases. */
    private static final int VALID_VERSION = 1;

    /** Invalid version below the configured minimum. */
    private static final int INVALID_VERSION = 0;

    /** Shared deprecation date referenced by the multi-date test cases. */
    private static final String DEPRECATED_SINCE = "2026-06-01";

    /** Shared sunset date referenced by multiple test cases. */
    private static final String SUNSET_AT = "2026-12-31";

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

        ApiMetaValidator.validate(ApiMetaConfig.disabled(), source, environment);

        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldRejectVersionBelowOne() {

        final ApiMetaConfig config
            = new ApiMetaConfig(true, "", "", Set.of(), new ApiMetaConfig.Versioning(INVALID_VERSION, false),
                ApiMetaConfig.Deprecation.NONE, ApiMetaConfig.ContentTypes.DEFAULTS);

        ApiMetaValidator.validate(config, source, environment);

        assertThat(environment.recorded().errors()).singleElement().asString().contains("version must be >= ");
    }

    @Test
    void shouldRejectMalformedDeprecationDate() {

        final ApiMetaConfig config
            = new ApiMetaConfig(true, "", "", Set.of(), new ApiMetaConfig.Versioning(VALID_VERSION, false),
                new ApiMetaConfig.Deprecation(false, "yesterday", "", ""), ApiMetaConfig.ContentTypes.DEFAULTS);

        ApiMetaValidator.validate(config, source, environment);

        assertThat(environment.recorded().errors()).singleElement()
            .asString()
            .contains("deprecatedSince must be an ISO-8601 date");
    }

    @Test
    void shouldRejectSunsetBeforeDeprecation() {

        final ApiMetaConfig config
            = new ApiMetaConfig(true, "", "", Set.of(), new ApiMetaConfig.Versioning(VALID_VERSION, false),
                new ApiMetaConfig.Deprecation(true, DEPRECATED_SINCE, "2026-05-01", ""),
                ApiMetaConfig.ContentTypes.DEFAULTS);

        ApiMetaValidator.validate(config, source, environment);

        assertThat(environment.recorded().errors()).singleElement()
            .asString()
            .contains("sunsetAt")
            .contains("must not be earlier than deprecatedSince");
    }

    @Test
    void shouldNotEmitOrderingErrorWhenOnlyDeprecatedSinceSet() {

        final ApiMetaConfig config
            = new ApiMetaConfig(true, "", "", Set.of(), new ApiMetaConfig.Versioning(VALID_VERSION, false),
                new ApiMetaConfig.Deprecation(true, DEPRECATED_SINCE, "", ""), ApiMetaConfig.ContentTypes.DEFAULTS);

        ApiMetaValidator.validate(config, source, environment);

        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldNotEmitOrderingErrorWhenOnlySunsetAtSet() {

        final ApiMetaConfig config
            = new ApiMetaConfig(true, "", "", Set.of(), new ApiMetaConfig.Versioning(VALID_VERSION, false),
                new ApiMetaConfig.Deprecation(true, "", SUNSET_AT, ""), ApiMetaConfig.ContentTypes.DEFAULTS);

        ApiMetaValidator.validate(config, source, environment);

        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldAcceptValidDateOrdering() {

        final ApiMetaConfig config
            = new ApiMetaConfig(true, "", "", Set.of(), new ApiMetaConfig.Versioning(VALID_VERSION, false),
                new ApiMetaConfig.Deprecation(true, DEPRECATED_SINCE, SUNSET_AT, "https://api.example.com/v2"),
                ApiMetaConfig.ContentTypes.DEFAULTS);

        ApiMetaValidator.validate(config, source, environment);

        assertThat(environment.recorded().errors()).isEmpty();
    }
}
