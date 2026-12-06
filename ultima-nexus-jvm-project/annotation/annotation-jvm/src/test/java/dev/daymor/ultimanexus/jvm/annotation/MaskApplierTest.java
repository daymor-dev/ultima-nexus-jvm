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

package dev.daymor.ultimanexus.jvm.annotation;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link MaskApplier} covering every
 * {@link MaskStrategy} variant.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class MaskApplierTest {

    /** Account-number-shaped sample value. */
    private static final String ACCOUNT = "1234567890";

    /** Email-shaped sample value. */
    private static final String EMAIL = "alice@example.com";

    /** The fixed-asterisk sentinel returned by FULL / fallback paths. */
    private static final String FULL_MASK = "***";

    @Test
    void shouldPassThroughNullInputRegardlessOfStrategy() {

        for (final MaskStrategy strategy: MaskStrategy.values()) {

            assertThat(MaskApplier.apply(null, strategy)).as("strategy=%s", strategy).isNull();
        }
    }

    @Nested
    class ExcludeStrategy {

        @Test
        void shouldReturnNullForNonNullInput() {

            assertThat(MaskApplier.apply(ACCOUNT, MaskStrategy.EXCLUDE)).isNull();
        }
    }

    @Nested
    class FullStrategy {

        @Test
        void shouldReturnFixedAsteriskSentinel() {

            assertThat(MaskApplier.apply(ACCOUNT, MaskStrategy.FULL)).isEqualTo(FULL_MASK);
        }

        @Test
        void shouldReturnFixedSentinelForSingleCharacterInput() {

            assertThat(MaskApplier.apply("a", MaskStrategy.FULL)).isEqualTo(FULL_MASK);
        }
    }

    @Nested
    class LastFourStrategy {

        @Test
        void shouldPreserveLastFourCharacters() {

            assertThat(MaskApplier.apply(ACCOUNT, MaskStrategy.LAST_FOUR)).isEqualTo("***7890");
        }

        @Test
        void shouldFallBackToFullMaskWhenInputShorterThanFive() {

            assertThat(MaskApplier.apply("1234", MaskStrategy.LAST_FOUR)).isEqualTo(FULL_MASK);
            assertThat(MaskApplier.apply("12", MaskStrategy.LAST_FOUR)).isEqualTo(FULL_MASK);
        }
    }

    @Nested
    class DomainOnlyStrategy {

        @Test
        void shouldPreserveDomainSuffix() {

            assertThat(MaskApplier.apply(EMAIL, MaskStrategy.DOMAIN_ONLY)).isEqualTo("***@example.com");
        }

        @Test
        void shouldFallBackToFullMaskWhenNoAtSign() {

            assertThat(MaskApplier.apply(ACCOUNT, MaskStrategy.DOMAIN_ONLY)).isEqualTo(FULL_MASK);
        }
    }

    @Nested
    class LengthOnlyStrategy {

        @Test
        void shouldReplaceWithSameLengthAsteriskSequence() {

            assertThat(MaskApplier.apply(ACCOUNT, MaskStrategy.LENGTH_ONLY)).isEqualTo("**********");
        }

        @Test
        void shouldReturnEmptyStringForEmptyInput() {

            assertThat(MaskApplier.apply("", MaskStrategy.LENGTH_ONLY)).isEmpty();
        }
    }
}
