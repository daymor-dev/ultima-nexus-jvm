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

package dev.daymor.ultimanexus.jvm.processor.common;

import java.util.Set;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link CrudOperationSet} covering factory methods,
 * query methods, and dependency-aware queries.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class CrudOperationSetTest {

    /** Operation name constant for save. */
    private static final String SAVE = "SAVE";

    /** Operation name constant for find-by-ID. */
    private static final String FIND_BY_ID = "FIND_BY_ID";

    /** Operation name constant for find-all. */
    private static final String FIND_ALL = "FIND_ALL";

    /** Operation name constant for total row-count. */
    private static final String COUNT = "COUNT";

    /** Operation name constant for exists-by-ID. */
    private static final String EXISTS_BY_ID = "EXISTS_BY_ID";

    /** Operation name constant for update-by-ID. */
    private static final String UPDATE_BY_ID = "UPDATE_BY_ID";

    /** Operation name constant for patch-by-ID. */
    private static final String PATCH_BY_ID = "PATCH_BY_ID";

    /** Operation name constant for delete-by-ID. */
    private static final String DELETE_BY_ID = "DELETE_BY_ID";

    /** Aggregate operation name. */
    private static final String AGGREGATE = "AGGREGATE";

    /** Total number of CRUD operations. */
    private static final int TOTAL_OPERATIONS = 9;

    /** All expected operation names (must match CrudOperation enum). */
    private static final Set<String> ALL_OPERATION_NAMES
        = Set.of(SAVE, FIND_BY_ID, FIND_ALL, COUNT, AGGREGATE, EXISTS_BY_ID, UPDATE_BY_ID, PATCH_BY_ID, DELETE_BY_ID);

    @Nested
    class FactoryMethodTests {

        @Test
        void shouldCreateSetWithAllOperations() {

            // Arrange & Act
            final CrudOperationSet all = CrudOperationSet.all();

            // Assert
            assertThat(all.hasSave()).isTrue();
            assertThat(all.hasFindById()).isTrue();
            assertThat(all.hasFindAll()).isTrue();
            assertThat(all.hasExistsById()).isTrue();
            assertThat(all.hasUpdateById()).isTrue();
            assertThat(all.hasPatchById()).isTrue();
            assertThat(all.hasDeleteById()).isTrue();
        }

        @Test
        void shouldCreateSetFromNames() {

            // Arrange & Act
            final CrudOperationSet ops = CrudOperationSet.of(SAVE, FIND_BY_ID);

            // Assert
            assertThat(ops.hasSave()).isTrue();
            assertThat(ops.hasFindById()).isTrue();
            assertThat(ops.hasExistsById()).isFalse();
            assertThat(ops.hasUpdateById()).isFalse();
            assertThat(ops.hasPatchById()).isFalse();
            assertThat(ops.hasDeleteById()).isFalse();
        }

        @Test
        void shouldCreateEmptySetFromNoNames() {

            // Arrange & Act
            final CrudOperationSet ops = CrudOperationSet.of();

            // Assert
            assertThat(ops.hasSave()).isFalse();
            assertThat(ops.hasFindById()).isFalse();
        }

        @Test
        void shouldThrowWhenNameIsInvalid() {

            assertThatThrownBy(() -> CrudOperationSet.of("INVALID")).isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        void shouldContainExactlyAllKnownOperations() {

            // This test enforces that CrudOperationSet.Op stays
            // in sync with the CrudOperation annotation enum.
            // If CrudOperation gains a new value, update Op and
            // ALL_OPERATION_NAMES or this test fails.
            assertThat(CrudOperationSet.all().operationNames()).isEqualTo(ALL_OPERATION_NAMES);
        }
    }

    @Nested
    class DependencyQueryTests {

        @Test
        void shouldNeedRepositoryFindByIdWhenFindByIdPresent() {

            // Arrange
            final CrudOperationSet ops = CrudOperationSet.of(FIND_BY_ID);

            // Assert
            assertThat(ops.needsRepositoryFindById()).isTrue();
        }

        @Test
        void shouldNeedRepositoryFindByIdWhenUpdateByIdPresent() {

            // Arrange
            final CrudOperationSet ops = CrudOperationSet.of(UPDATE_BY_ID);

            // Assert
            assertThat(ops.needsRepositoryFindById()).isTrue();
        }

        @Test
        void shouldNeedRepositoryFindByIdWhenPatchByIdPresent() {

            // Arrange
            final CrudOperationSet ops = CrudOperationSet.of(PATCH_BY_ID);

            // Assert
            assertThat(ops.needsRepositoryFindById()).isTrue();
        }

        @Test
        void shouldNotNeedRepositoryFindByIdWhenOnlySave() {

            // Arrange
            final CrudOperationSet ops = CrudOperationSet.of(SAVE);

            // Assert
            assertThat(ops.needsRepositoryFindById()).isFalse();
        }

        @Test
        void shouldNeedRepositoryExistsByIdWhenExistsByIdPresent() {

            // Arrange
            final CrudOperationSet ops = CrudOperationSet.of(EXISTS_BY_ID);

            // Assert
            assertThat(ops.needsRepositoryExistsById()).isTrue();
        }

        @Test
        void shouldNotNeedRepositoryExistsByIdWhenOnlySave() {

            // Arrange
            final CrudOperationSet ops = CrudOperationSet.of(SAVE);

            // Assert
            assertThat(ops.needsRepositoryExistsById()).isFalse();
        }
    }

    @Nested
    class OperationNamesTests {

        @Test
        void shouldReturnOperationNames() {

            // Arrange
            final CrudOperationSet ops = CrudOperationSet.of(SAVE, DELETE_BY_ID);

            // Assert
            assertThat(ops.operationNames()).containsExactlyInAnyOrder(SAVE, DELETE_BY_ID);
        }

        @Test
        void shouldReturnAllNamesForAll() {

            // Arrange
            final CrudOperationSet all = CrudOperationSet.all();

            // Assert
            assertThat(all.operationNames()).hasSize(TOTAL_OPERATIONS);
        }
    }

    @Nested
    class ImmutableFilterTests {

        @Test
        void shouldRemoveAllWriteOpsWhenStartingFromAll() {

            // Arrange
            final CrudOperationSet readOnly = CrudOperationSet.all().withoutWriteOps();

            // Assert
            assertThat(readOnly.hasSave()).isFalse();
            assertThat(readOnly.hasUpdateById()).isFalse();
            assertThat(readOnly.hasPatchById()).isFalse();
            assertThat(readOnly.hasDeleteById()).isFalse();
            assertThat(readOnly.hasFindById()).isTrue();
            assertThat(readOnly.hasFindAll()).isTrue();
            assertThat(readOnly.hasExistsById()).isTrue();
        }

        @Test
        void shouldPreserveReadOpsAndReturnEmptyWhenOnlyWriteOpsWereSet() {

            // Arrange
            final CrudOperationSet writeOnly = CrudOperationSet.of(SAVE, UPDATE_BY_ID, DELETE_BY_ID);

            // Act
            final CrudOperationSet readOnly = writeOnly.withoutWriteOps();

            // Assert
            assertThat(readOnly.operationNames()).isEmpty();
        }

        @Test
        void shouldBeNoOpWhenSetContainsNoWriteOps() {

            // Arrange
            final CrudOperationSet readSet = CrudOperationSet.of(FIND_BY_ID, EXISTS_BY_ID);

            // Act
            final CrudOperationSet filtered = readSet.withoutWriteOps();

            // Assert
            assertThat(filtered).isEqualTo(readSet);
        }

        @Test
        void shouldReturnTrueFromHasAnyWriteOpWhenSavePresent() {

            assertThat(CrudOperationSet.of(SAVE).hasAnyWriteOp()).isTrue();
            assertThat(CrudOperationSet.of(UPDATE_BY_ID).hasAnyWriteOp()).isTrue();
            assertThat(CrudOperationSet.of(PATCH_BY_ID).hasAnyWriteOp()).isTrue();
            assertThat(CrudOperationSet.of(DELETE_BY_ID).hasAnyWriteOp()).isTrue();
        }

        @Test
        void shouldReturnFalseFromHasAnyWriteOpWhenOnlyReadOpsPresent() {

            assertThat(CrudOperationSet.of(FIND_BY_ID, EXISTS_BY_ID).hasAnyWriteOp()).isFalse();
            assertThat(CrudOperationSet.of().hasAnyWriteOp()).isFalse();
        }
    }

    @Nested
    class TransitionWriteTests {

        @Test
        void shouldAddSaveAndUpdateByIdToReadOnlySetWithoutTouchingTheRest() {

            // Arrange
            final CrudOperationSet readOnly = CrudOperationSet.of(FIND_BY_ID, FIND_ALL);

            // Act
            final CrudOperationSet withWrites = readOnly.withTransitionWrites();

            // Assert
            assertThat(withWrites.hasSave()).isTrue();
            assertThat(withWrites.hasUpdateById()).isTrue();
            assertThat(withWrites.hasFindById()).isTrue();
            assertThat(withWrites.hasFindAll()).isTrue();
            assertThat(withWrites.hasDeleteById()).isFalse();
            assertThat(withWrites.hasPatchById()).isFalse();
            assertThat(readOnly.hasSave()).isFalse();
        }

        @Test
        void shouldBeEqualToTheOriginalWhenTheWritesAreAlreadyThere() {

            // Arrange
            final CrudOperationSet set = CrudOperationSet.of(SAVE, FIND_BY_ID, UPDATE_BY_ID);

            // Assert
            assertThat(set.withTransitionWrites()).isEqualTo(set);
        }
    }

    @Nested
    class InternalSaveTests {

        /** Operation name constant for the internal save. */
        private static final String SAVE_INTERNAL = "SAVE_INTERNAL";

        @Test
        void shouldKeepTheServiceSaveButNotExposeItWhenOnlySaveInternalIsRequested() {

            // Arrange
            final CrudOperationSet ops = CrudOperationSet.of(SAVE_INTERNAL, FIND_BY_ID);

            // Assert
            assertThat(ops.hasSave()).isTrue();
            assertThat(ops.exposesSave()).isFalse();
            assertThat(ops.hasAnyWriteOp()).isTrue();
        }

        @Test
        void shouldExposeTheSaveWhenSaveIsRequested() {

            assertThat(CrudOperationSet.of(SAVE).exposesSave()).isTrue();
            assertThat(CrudOperationSet.all().exposesSave()).isTrue();
        }

        @Test
        void shouldExposeTheSaveWhenBothSaveAndSaveInternalAreRequested() {

            // Arrange
            final CrudOperationSet ops = CrudOperationSet.of(SAVE_INTERNAL, SAVE);

            // Assert
            assertThat(ops.hasSave()).isTrue();
            assertThat(ops.exposesSave()).isTrue();
        }

        @Test
        void shouldHaveNoSaveWhenNeitherIsRequested() {

            // Arrange
            final CrudOperationSet ops = CrudOperationSet.of(FIND_BY_ID);

            // Assert
            assertThat(ops.hasSave()).isFalse();
            assertThat(ops.exposesSave()).isFalse();
        }

        @Test
        void shouldDropTheInternalSaveWhenWritesAreRemoved() {

            // Arrange
            final CrudOperationSet ops = CrudOperationSet.of(SAVE_INTERNAL, FIND_BY_ID).withoutWriteOps();

            // Assert
            assertThat(ops.hasSave()).isFalse();
            assertThat(ops.hasFindById()).isTrue();
        }

        @Test
        void shouldKeepTheInternalSaveWhenOnlyWritesAreKept() {

            // Arrange
            final CrudOperationSet ops = CrudOperationSet.of(SAVE_INTERNAL, FIND_BY_ID).writeOpsOnly();

            // Assert
            assertThat(ops.hasSave()).isTrue();
            assertThat(ops.exposesSave()).isFalse();
            assertThat(ops.hasFindById()).isFalse();
        }

        @Test
        void shouldHaveSaveAndUpdateWhenTransitionNeedsWrites() {

            // Arrange
            final CrudOperationSet ops = CrudOperationSet.of(SAVE_INTERNAL).withTransitionWrites();

            // Assert
            assertThat(ops.hasSave()).isTrue();
            assertThat(ops.hasUpdateById()).isTrue();
        }
    }

    @Nested
    class EqualityTests {

        @Test
        void shouldBeEqualWhenSameOperations() {

            // Arrange
            final CrudOperationSet first = CrudOperationSet.of(SAVE, FIND_BY_ID);
            final CrudOperationSet second = CrudOperationSet.of(FIND_BY_ID, SAVE);

            // Assert
            assertThat(first).isEqualTo(second);
            assertThat(first.hashCode()).isEqualTo(second.hashCode());
        }

        @Test
        void shouldNotBeEqualWhenDifferentOperations() {

            // Arrange
            final CrudOperationSet first = CrudOperationSet.of(SAVE);
            final CrudOperationSet second = CrudOperationSet.of(DELETE_BY_ID);

            // Assert
            assertThat(first).isNotEqualTo(second);
        }
    }
}
