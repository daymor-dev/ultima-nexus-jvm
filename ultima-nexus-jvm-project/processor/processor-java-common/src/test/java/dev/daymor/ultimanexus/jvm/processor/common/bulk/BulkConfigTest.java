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

package dev.daymor.ultimanexus.jvm.processor.common.bulk;

import java.util.EnumSet;
import java.util.Set;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.annotation.BulkSafety;
import dev.daymor.ultimanexus.jvm.annotation.BulkStrategy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for the {@link BulkConfig} record's invariants and
 * convenience accessors.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class BulkConfigTest {

    /** Shared inherit-everything safety policy used across tests. */
    private static final BulkSafetyPolicies INHERIT_ALL = BulkSafetyPolicies.inheritAll();

    @Nested
    class FactoryDefaults {

        @Test
        void shouldReturnEmptyOperationSetWhenDisabled() {

            // Act
            final BulkConfig config = BulkConfig.disabled();

            // Assert
            assertThat(config.enabled()).isFalse();
            assertThat(config.operations()).isEmpty();
            assertThat(config.cascadingRelationships()).isFalse();
        }

        @Test
        void shouldReturnSafePublicApiOperationSetWhenDefaults() {

            // Act
            final BulkConfig config = BulkConfig.defaults();

            // Assert
            assertThat(config.enabled()).isTrue();
            assertThat(config.operations()).containsExactlyInAnyOrder(BulkOperation.SAVE_ALL,
                BulkOperation.UPDATE_FILTERED, BulkOperation.PATCH_FILTERED, BulkOperation.DELETE_FILTERED);
            assertThat(config.defaultStrategy()).isEqualTo(BulkStrategy.PARTIAL);
            assertThat(config.maxItemsPerRequest()).isNegative();
            assertThat(config.maxAffectedRows()).isNegative();
            assertThat(config.safety().filterRequired()).isEqualTo(BulkSafety.INHERIT);
            assertThat(config.safety().idempotencyRequired()).isEqualTo(BulkSafety.INHERIT);
            assertThat(config.dryRunEnabled()).isTrue();
            assertThat(config.cascadingRelationships()).isFalse();
        }

        @Test
        void shouldReturnSameDisabledInstanceAcrossCalls() {

            // Act / Assert
            assertThat(BulkConfig.disabled()).isSameAs(BulkConfig.disabled());
        }

        @Test
        void shouldReturnSameDefaultsInstanceAcrossCalls() {

            // Act / Assert
            assertThat(BulkConfig.defaults()).isSameAs(BulkConfig.defaults());
        }
    }

    @Nested
    class CanonicalConstructorInvariants {

        @Test
        void shouldRejectNullOperations() {

            // Act / Assert
            assertThatThrownBy(() -> new BulkConfig(null, BulkStrategy.PARTIAL, -1, -1, INHERIT_ALL, true, false))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("operations");
        }

        @Test
        void shouldRejectNullDefaultStrategy() {

            // Arrange
            final Set<BulkOperation> operations = EnumSet.of(BulkOperation.SAVE_ALL);

            // Act / Assert
            assertThatThrownBy(() -> new BulkConfig(operations, null, -1, -1, INHERIT_ALL, true, false))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("defaultStrategy");
        }

        @Test
        void shouldRejectNullSafety() {

            // Arrange
            final Set<BulkOperation> operations = EnumSet.of(BulkOperation.SAVE_ALL);

            // Act / Assert
            assertThatThrownBy(() -> new BulkConfig(operations, BulkStrategy.PARTIAL, -1, -1, null, true, false))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("safety");
        }

        @Test
        void shouldDefensivelyCopyOperationsSoMutationsToSourceDoNotLeak() {

            // Arrange
            final Set<BulkOperation> source = EnumSet.of(BulkOperation.SAVE_ALL);
            final BulkConfig config = new BulkConfig(source, BulkStrategy.PARTIAL, -1, -1, INHERIT_ALL, true, false);

            // Act
            source.add(BulkOperation.DELETE_ALL);

            // Assert
            assertThat(config.operations()).containsExactly(BulkOperation.SAVE_ALL);
        }

        @Test
        void shouldRejectAttemptsToMutateExposedOperationSet() {

            // Arrange
            final BulkConfig config = new BulkConfig(EnumSet.of(BulkOperation.SAVE_ALL), BulkStrategy.PARTIAL, -1, -1,
                INHERIT_ALL, true, false);

            // Act / Assert
            assertThatThrownBy(() -> config.operations().add(BulkOperation.DELETE_ALL))
                .isInstanceOf(UnsupportedOperationException.class);
        }

        @Test
        void shouldNormaliseEmptyOperationSetToImmutableEmptySet() {

            // Act
            final BulkConfig config = new BulkConfig(EnumSet.noneOf(BulkOperation.class), BulkStrategy.PARTIAL, -1, -1,
                INHERIT_ALL, true, false);

            // Assert
            assertThat(config.operations()).isEmpty();
            assertThat(config.enabled()).isFalse();
        }
    }

    @Nested
    class FamilyAccessors {

        @Test
        void shouldFlagBodyDrivenOperationsWhenAnyBodyOpSelected() {

            // Arrange
            final BulkConfig config = new BulkConfig(EnumSet.of(BulkOperation.UPDATE_ALL), BulkStrategy.PARTIAL, -1, -1,
                INHERIT_ALL, true, false);

            // Act / Assert
            assertThat(config.hasBodyDrivenOperations()).isTrue();
            assertThat(config.hasFilteredOperations()).isFalse();
        }

        @Test
        void shouldFlagFilteredOperationsWhenAnyFilteredOpSelected() {

            // Arrange
            final BulkConfig config = new BulkConfig(EnumSet.of(BulkOperation.PATCH_FILTERED), BulkStrategy.PARTIAL, -1,
                -1, INHERIT_ALL, true, false);

            // Act / Assert
            assertThat(config.hasFilteredOperations()).isTrue();
            assertThat(config.hasBodyDrivenOperations()).isFalse();
        }

        @Test
        void shouldFlagBothFamiliesWhenMixedSelection() {

            // Arrange
            final BulkConfig config = new BulkConfig(EnumSet.of(BulkOperation.SAVE_ALL, BulkOperation.DELETE_FILTERED),
                BulkStrategy.PARTIAL, -1, -1, INHERIT_ALL, true, false);

            // Act / Assert
            assertThat(config.hasBodyDrivenOperations()).isTrue();
            assertThat(config.hasFilteredOperations()).isTrue();
        }
    }
}
