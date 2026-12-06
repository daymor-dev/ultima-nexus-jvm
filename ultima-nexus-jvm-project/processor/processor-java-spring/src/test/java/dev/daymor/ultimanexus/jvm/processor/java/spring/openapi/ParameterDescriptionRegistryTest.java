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

import java.util.Optional;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ParameterDescriptionRegistry}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ParameterDescriptionRegistryTest {

    /** RFC 7232 standard token expected on every conditional-request header description. */
    private static final String RFC_7232 = "RFC 7232";

    /** Filter parameter token shared between the registry key and its description prose. */
    private static final String FILTER_PARAM = "filter";

    @Test
    void shouldResolveIdAsResourceIdentifier() {

        final Optional<String> description = ParameterDescriptionRegistry.lookup("id");

        assertThat(description).hasValueSatisfying(value -> assertThat(value).contains("Identifier"));
    }

    @Test
    void shouldResolveIfMatchToRfc7232Description() {

        final Optional<String> description = ParameterDescriptionRegistry.lookup("ifMatch");

        assertThat(description).hasValueSatisfying(value -> {

            assertThat(value).contains(RFC_7232);
            assertThat(value).contains("If-Match");
        });
    }

    @Test
    void shouldResolveIfNoneMatchToRfc7232Description() {

        final Optional<String> description = ParameterDescriptionRegistry.lookup("ifNoneMatch");

        assertThat(description).hasValueSatisfying(value -> {

            assertThat(value).contains(RFC_7232);
            assertThat(value).contains("If-None-Match");
            assertThat(value).contains("304");
        });
    }

    @Test
    void shouldResolveIfModifiedSinceToRfc7232Description() {

        final Optional<String> description = ParameterDescriptionRegistry.lookup("ifModifiedSince");

        assertThat(description).hasValueSatisfying(value -> {

            assertThat(value).contains(RFC_7232);
            assertThat(value).contains("If-Modified-Since");
        });
    }

    @Test
    void shouldResolveIfUnmodifiedSinceToRfc7232Description() {

        final Optional<String> description = ParameterDescriptionRegistry.lookup("ifUnmodifiedSince");

        assertThat(description).hasValueSatisfying(value -> {

            assertThat(value).contains(RFC_7232);
            assertThat(value).contains("If-Unmodified-Since");
        });
    }

    @Test
    void shouldResolveContentTypeToPatchStrategyDescription() {

        final Optional<String> description = ParameterDescriptionRegistry.lookup("contentType");

        assertThat(description).hasValueSatisfying(value -> {

            assertThat(value).contains("application/json-patch+json");
            assertThat(value).contains("application/merge-patch+json");
        });
    }

    @Test
    void shouldResolveFilterToTypedFilterDescription() {

        final Optional<String> description = ParameterDescriptionRegistry.lookup(FILTER_PARAM);

        assertThat(description).hasValueSatisfying(value -> assertThat(value).contains(FILTER_PARAM));
    }

    @Test
    void shouldResolveAggregateToTypedAggregateDescription() {

        final Optional<String> description = ParameterDescriptionRegistry.lookup("aggregate");

        assertThat(description).hasValueSatisfying(value -> assertThat(value).contains("aggregation"));
    }

    @Test
    void shouldReturnEmptyForUnknownParameter() {

        assertThat(ParameterDescriptionRegistry.lookup("madeUpName")).isEmpty();
    }
}
