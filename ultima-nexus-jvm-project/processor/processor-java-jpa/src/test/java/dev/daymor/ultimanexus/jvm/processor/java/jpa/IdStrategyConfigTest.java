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

package dev.daymor.ultimanexus.jvm.processor.java.jpa;

import java.util.UUID;

import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link IdStrategyConfig} resolution of ID
 * generation strategies.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class IdStrategyConfigTest {

    /** The UUID type used as ID. */
    private static final TypeName UUID_TYPE = TypeName.get(UUID.class);

    /** The Long type used as ID. */
    private static final TypeName LONG_TYPE = TypeName.get(Long.class);

    /** The String type used as ID. */
    private static final TypeName STRING_TYPE = TypeName.get(String.class);

    /** The default allocation size. */
    private static final int DEFAULT_ALLOCATION_SIZE = 50;

    /** The AUTO strategy name. */
    private static final String STRATEGY_AUTO = "AUTO";

    /** The IDENTITY strategy name. */
    private static final String STRATEGY_IDENTITY = "IDENTITY";

    /** The SEQUENCE strategy name. */
    private static final String STRATEGY_SEQUENCE = "SEQUENCE";

    /** The UUIDv4 strategy name. */
    private static final String STRATEGY_UUID_V4 = "UUIDv4";

    /** The TSID strategy name. */
    private static final String STRATEGY_TSID = "TSID";

    @Nested
    class DefaultConfigTests {

        @Test
        void shouldHaveAutoStrategy() {

            assertThat(IdStrategyConfig.DEFAULT.strategy()).isEqualTo(STRATEGY_AUTO);
        }

        @Test
        void shouldHaveEmptySequence() {

            assertThat(IdStrategyConfig.DEFAULT.sequence()).isEmpty();
        }

        @Test
        void shouldHaveDefaultAllocationSize() {

            assertThat(IdStrategyConfig.DEFAULT.allocationSize()).isEqualTo(DEFAULT_ALLOCATION_SIZE);
        }

        @Test
        void shouldHaveEmptyColumnName() {

            assertThat(IdStrategyConfig.DEFAULT.columnName()).isEmpty();
        }

        @Test
        void shouldNotBeExplicit() {

            assertThat(IdStrategyConfig.DEFAULT.isExplicit()).isFalse();
        }
    }

    @Nested
    class EffectiveStrategyTests {

        @Test
        void shouldResolveUuidV7WhenAutoAndUuidType() {

            // Arrange & Act
            final String effective = IdStrategyConfig.DEFAULT.resolveEffectiveStrategy(UUID_TYPE);

            // Assert
            assertThat(effective).isEqualTo("UUIDv7");
        }

        @Test
        void shouldResolveIdentityWhenAutoAndLongType() {

            // Arrange & Act
            final String effective = IdStrategyConfig.DEFAULT.resolveEffectiveStrategy(LONG_TYPE);

            // Assert
            assertThat(effective).isEqualTo(STRATEGY_IDENTITY);
        }

        @Test
        void shouldResolveIdentityWhenAutoAndPrimitiveLong() {

            // Arrange & Act
            final String effective = IdStrategyConfig.DEFAULT.resolveEffectiveStrategy(TypeName.LONG);

            // Assert
            assertThat(effective).isEqualTo(STRATEGY_IDENTITY);
        }

        @Test
        void shouldResolveIdentityWhenAutoAndUnknownType() {

            // Arrange & Act
            final String effective = IdStrategyConfig.DEFAULT.resolveEffectiveStrategy(STRING_TYPE);

            // Assert
            assertThat(effective).isEqualTo(STRATEGY_IDENTITY);
        }

        @Test
        void shouldReturnExplicitStrategyRegardlessOfType() {

            // Arrange
            final IdStrategyConfig config
                = new IdStrategyConfig(STRATEGY_SEQUENCE, "seq", DEFAULT_ALLOCATION_SIZE, "", false);

            // Act
            final String effective = config.resolveEffectiveStrategy(UUID_TYPE);

            // Assert
            assertThat(effective).isEqualTo(STRATEGY_SEQUENCE);
        }

        @Test
        void shouldReturnUuidV4WhenExplicitlySet() {

            // Arrange
            final IdStrategyConfig config
                = new IdStrategyConfig(STRATEGY_UUID_V4, "", DEFAULT_ALLOCATION_SIZE, "", false);

            // Act
            final String effective = config.resolveEffectiveStrategy(UUID_TYPE);

            // Assert
            assertThat(effective).isEqualTo(STRATEGY_UUID_V4);
        }

        @Test
        void shouldReturnTsidWhenExplicitlySet() {

            // Arrange
            final IdStrategyConfig config = new IdStrategyConfig(STRATEGY_TSID, "", DEFAULT_ALLOCATION_SIZE, "", false);

            // Act
            final String effective = config.resolveEffectiveStrategy(LONG_TYPE);

            // Assert
            assertThat(effective).isEqualTo(STRATEGY_TSID);
        }
    }

    @Nested
    class ExplicitTests {

        @Test
        void shouldBeExplicitWhenStrategyIsNotAuto() {

            // Arrange
            final IdStrategyConfig config
                = new IdStrategyConfig(STRATEGY_SEQUENCE, "", DEFAULT_ALLOCATION_SIZE, "", false);

            // Assert
            assertThat(config.isExplicit()).isTrue();
        }

        @Test
        void shouldNotBeExplicitWhenStrategyIsAuto() {

            // Arrange
            final IdStrategyConfig config = new IdStrategyConfig(STRATEGY_AUTO, "", DEFAULT_ALLOCATION_SIZE, "", false);

            // Assert
            assertThat(config.isExplicit()).isFalse();
        }
    }
}
