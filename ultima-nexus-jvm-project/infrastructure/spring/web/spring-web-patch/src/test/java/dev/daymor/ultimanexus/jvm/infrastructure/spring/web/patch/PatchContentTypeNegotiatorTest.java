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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.patch;

import java.util.EnumSet;
import java.util.Set;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.PatchStrategy;
import dev.daymor.ultimanexus.jvm.application.exception.UnsupportedPatchStrategyException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

/**
 * Unit tests for {@link PatchContentTypeNegotiator} mapping rules
 * and per-resource allow-list enforcement.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class PatchContentTypeNegotiatorTest {

    /** All three strategies — used as the maximally-permissive allow-list. */
    private static final Set<PatchStrategy> ALL = EnumSet.allOf(PatchStrategy.class);

    /** Allow-list permitting only the legacy partial-DTO strategy. */
    private static final Set<PatchStrategy> ONLY_MERGE_DTO = EnumSet.of(PatchStrategy.MERGE_DTO);

    /** {@code application/json} media-type literal. */
    private static final String APPLICATION_JSON = "application/json";

    /** {@code application/json-patch+json} media-type literal. */
    private static final String APPLICATION_JSON_PATCH = "application/json-patch+json";

    /** {@code application/merge-patch+json} media-type literal. */
    private static final String APPLICATION_MERGE_PATCH = "application/merge-patch+json";

    /** Negotiator under test, wired with framework defaults. */
    private final PatchContentTypeNegotiator negotiator = new PatchContentTypeNegotiator(PatchProperties.defaults());

    @Nested
    class MappingTests {

        @Test
        void shouldMapApplicationJsonToMergeDto() {

            assertThat(negotiator.negotiate(APPLICATION_JSON, ALL)).isEqualTo(PatchStrategy.MERGE_DTO);
        }

        @Test
        void shouldMapMergePatchMediaTypeToMergePatch() {

            assertThat(negotiator.negotiate(APPLICATION_MERGE_PATCH, ALL)).isEqualTo(PatchStrategy.MERGE_PATCH);
        }

        @Test
        void shouldMapJsonPatchMediaTypeToJsonPatch() {

            assertThat(negotiator.negotiate(APPLICATION_JSON_PATCH, ALL)).isEqualTo(PatchStrategy.JSON_PATCH);
        }

        @Test
        void shouldFallBackToDefaultStrategyWhenHeaderAbsent() {

            assertThat(negotiator.negotiate(null, ALL)).isEqualTo(PatchStrategy.MERGE_DTO);
        }

        @Test
        void shouldFallBackToDefaultStrategyWhenHeaderBlank() {

            assertThat(negotiator.negotiate("   ", ALL)).isEqualTo(PatchStrategy.MERGE_DTO);
        }

        @Test
        void shouldHonourCharsetParameterOnRecognisedMediaType() {

            assertThat(negotiator.negotiate(APPLICATION_MERGE_PATCH + "; charset=UTF-8", ALL))
                .isEqualTo(PatchStrategy.MERGE_PATCH);
        }
    }

    @Nested
    class AllowListEnforcementTests {

        @Test
        void shouldRejectStrategyOutsideAllowList() {

            assertThatExceptionOfType(UnsupportedPatchStrategyException.class)
                .isThrownBy(() -> negotiator.negotiate(APPLICATION_JSON_PATCH, ONLY_MERGE_DTO))
                .withMessageContaining(APPLICATION_JSON_PATCH)
                .withMessageContaining(APPLICATION_JSON);
        }

        @Test
        void shouldRejectMalformedContentType() {

            assertThatExceptionOfType(UnsupportedPatchStrategyException.class)
                .isThrownBy(() -> negotiator.negotiate("not a valid mime type @@@", ALL))
                .withMessageContaining("Malformed Content-Type");
        }

        @Test
        void shouldRejectUnknownMediaType() {

            assertThatExceptionOfType(UnsupportedPatchStrategyException.class)
                .isThrownBy(() -> negotiator.negotiate("application/xml", ALL))
                .withMessageContaining("does not map to any known PATCH strategy");
        }

        @Test
        void shouldRejectEmptyAllowList() {

            assertThatIllegalArgumentException()
                .isThrownBy(() -> negotiator.negotiate(APPLICATION_JSON, EnumSet.noneOf(PatchStrategy.class)))
                .withMessageContaining("at least one PatchStrategy");
        }
    }
}
