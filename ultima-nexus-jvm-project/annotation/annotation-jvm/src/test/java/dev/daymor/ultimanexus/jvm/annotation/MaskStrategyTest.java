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
 * Unit tests for {@link MaskStrategy} verifying enum constants
 * and value completeness.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class MaskStrategyTest {

    @Nested
    class EnumConstantTests {

        @Test
        void shouldContainAllExpectedStrategiesInOrder() {

            assertThat(MaskStrategy.values()).containsExactly(MaskStrategy.EXCLUDE, MaskStrategy.FULL,
                MaskStrategy.LAST_FOUR, MaskStrategy.DOMAIN_ONLY, MaskStrategy.LENGTH_ONLY);
        }

        @Test
        void shouldResolveFromNameWhenExclude() {

            assertThat(MaskStrategy.valueOf("EXCLUDE")).isEqualTo(MaskStrategy.EXCLUDE);
        }

        @Test
        void shouldResolveFromNameWhenFull() {

            assertThat(MaskStrategy.valueOf("FULL")).isEqualTo(MaskStrategy.FULL);
        }

        @Test
        void shouldResolveFromNameWhenLastFour() {

            assertThat(MaskStrategy.valueOf("LAST_FOUR")).isEqualTo(MaskStrategy.LAST_FOUR);
        }

        @Test
        void shouldResolveFromNameWhenDomainOnly() {

            assertThat(MaskStrategy.valueOf("DOMAIN_ONLY")).isEqualTo(MaskStrategy.DOMAIN_ONLY);
        }

        @Test
        void shouldResolveFromNameWhenLengthOnly() {

            assertThat(MaskStrategy.valueOf("LENGTH_ONLY")).isEqualTo(MaskStrategy.LENGTH_ONLY);
        }
    }
}
