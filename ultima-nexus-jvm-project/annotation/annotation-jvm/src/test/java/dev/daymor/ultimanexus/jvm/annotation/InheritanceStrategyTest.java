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
 * Unit tests for {@link InheritanceStrategy} verifying enum constants
 * and value completeness.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class InheritanceStrategyTest {

    @Nested
    class EnumConstantTests {

        @Test
        void shouldContainAllExpectedStrategiesInOrder() {

            assertThat(InheritanceStrategy.values()).containsExactly(InheritanceStrategy.NONE,
                InheritanceStrategy.SINGLE_TABLE, InheritanceStrategy.JOINED, InheritanceStrategy.TABLE_PER_CLASS,
                InheritanceStrategy.MAPPED_SUPERCLASS);
        }

        @Test
        void shouldResolveFromNameWhenNone() {

            assertThat(InheritanceStrategy.valueOf("NONE")).isEqualTo(InheritanceStrategy.NONE);
        }

        @Test
        void shouldResolveFromNameWhenSingleTable() {

            assertThat(InheritanceStrategy.valueOf("SINGLE_TABLE")).isEqualTo(InheritanceStrategy.SINGLE_TABLE);
        }

        @Test
        void shouldResolveFromNameWhenJoined() {

            assertThat(InheritanceStrategy.valueOf("JOINED")).isEqualTo(InheritanceStrategy.JOINED);
        }

        @Test
        void shouldResolveFromNameWhenTablePerClass() {

            assertThat(InheritanceStrategy.valueOf("TABLE_PER_CLASS")).isEqualTo(InheritanceStrategy.TABLE_PER_CLASS);
        }

        @Test
        void shouldResolveFromNameWhenMappedSuperclass() {

            assertThat(InheritanceStrategy.valueOf("MAPPED_SUPERCLASS"))
                .isEqualTo(InheritanceStrategy.MAPPED_SUPERCLASS);
        }
    }
}
